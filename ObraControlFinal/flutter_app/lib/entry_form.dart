import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:uuid/uuid.dart';

import 'api.dart';
import 'design.dart';

enum Entry { obra, material, movimiento }

Future<Json?> openEntry(
  BuildContext context,
  ObraApi api,
  Entry kind, {
  int? obraId,
  List<Json> materials = const [],
  List<Json> ledger = const [],
}) => showDialog<Json>(
  context: context,
  barrierDismissible: false,
  builder: (_) => EntryForm(
    api: api,
    kind: kind,
    obraId: obraId,
    materials: materials,
    ledger: ledger,
  ),
);

class EntryForm extends StatefulWidget {
  final Entry kind;
  final ObraApi api;
  final int? obraId;
  final List<Json> materials, ledger;
  const EntryForm({
    super.key,
    required this.kind,
    required this.api,
    required this.obraId,
    required this.materials,
    required this.ledger,
  });
  @override
  State<EntryForm> createState() => _EntryFormState();
}

class _EntryFormState extends State<EntryForm> {
  final form = GlobalKey<FormState>();
  final fields = <String, TextEditingController>{};
  String type = 'INGRESO', requestId = const Uuid().v4();
  String? last, error;
  int? material, salida;
  bool busy = false;
  Entry get kind => widget.kind;
  @override
  void initState() {
    super.initState();
    material = widget.materials.firstOrNull?['id'];
  }

  @override
  void dispose() {
    for (final c in fields.values) {
      c.dispose();
    }
    super.dispose();
  }

  String val(String key) => fields[key]?.text.trim() ?? '';
  num? number(String key) => num.tryParse(val(key).replaceAll(',', '.'));
  Widget field(
    String key,
    String label, {
    bool numeric = false,
    bool required = true,
  }) {
    final controller = fields.putIfAbsent(key, () => TextEditingController());
    return TextFormField(
      key: ValueKey(key),
      controller: controller,
      enabled: !busy,
      decoration: InputDecoration(labelText: label),
      keyboardType: numeric
          ? const TextInputType.numberWithOptions(decimal: true)
          : TextInputType.text,
      validator: (v) {
        if (required && (v ?? '').trim().isEmpty) return 'Completa este campo.';
        if (numeric &&
            (!RegExp(r'^\d+([.,]\d+)?$').hasMatch((v ?? '').trim()) ||
                number(key) == null)) {
          return 'Ingresa un número válido.';
        }
        return null;
      },
    );
  }

  Widget select<T>(
    String label,
    T? selected,
    Map<T, String> options,
    ValueChanged<T?> change, {
    Key? key,
  }) => DropdownButtonFormField<T>(
    key: key,
    initialValue: selected,
    isExpanded: true,
    decoration: InputDecoration(labelText: label),
    items: options.entries
        .map(
          (e) => DropdownMenuItem(
            value: e.key,
            child: Text(e.value, overflow: TextOverflow.ellipsis),
          ),
        )
        .toList(),
    onChanged: busy ? null : change,
    validator: (v) => v == null ? 'Selecciona una opción.' : null,
  );
  Json get mat => widget.materials.firstWhere((m) => m['id'] == material);
  List<Json> get available => widget.ledger
      .where(
        (m) =>
            m['tipo'] == 'SALIDA' &&
            m['materialId'] == material &&
            remaining(m) > 0,
      )
      .toList();
  num remaining(Json out) => widget.ledger
      .where((m) => m['salidaId'] == out['id'])
      .fold<num>(out['cantidad'], (left, m) => left - m['cantidad']);
  Future<void> submit() async {
    if (busy || !form.currentState!.validate()) return;
    final root = 'obras/${widget.obraId}';
    String path;
    Json data;
    switch (kind) {
      case Entry.obra:
        path = 'obras';
        data = {'nombre': val('nombre'), 'direccion': val('direccion')};
        break;
      case Entry.material:
        path = '$root/materiales';
        data = {
          for (final k in ['codigo', 'nombre', 'unidad', 'ubicacion'])
            k: val(k),
          for (final k in ['costoUnitario', 'stockMinimo', 'stockObjetivo'])
            k: number(k),
        };
        break;
      case Entry.movimiento:
        path = '$root/movimientos';
        data = {
          'materialId': material,
          'tipo': type,
          'cantidad': number('cantidad'),
          if (type == 'SALIDA') ...{
            'partida': val('partida'),
            'zona': val('zona'),
          },
          if (type == 'DEVOLUCION') 'salidaId': salida,
          if (type == 'CONTEO') 'saldoEsperado': mat['stockActual'],
          if (val('observacion').isNotEmpty) 'observacion': val('observacion'),
        };
        final signature = jsonEncode(data);
        if (last != signature) {
          requestId = const Uuid().v4();
          last = signature;
        }
        data['solicitudId'] = requestId;
    }
    setState(() {
      busy = true;
      error = null;
    });
    try {
      final result = await widget.api.save(path, data);
      if (mounted) Navigator.pop(context, result);
    } catch (e) {
      if (mounted) {
        setState(() {
          busy = false;
          error = e.toString();
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final isMove = kind == Entry.movimiento;
    final children = <Widget>[
      if (kind != Entry.movimiento)
        field(
          'nombre',
          kind == Entry.obra ? 'Nombre de la obra' : 'Nombre del material',
        ),
      if (kind == Entry.obra) field('direccion', 'Dirección'),
      if (kind == Entry.material) ...[
        field('codigo', 'Código'),
        field('unidad', 'Unidad de medida'),
        field('ubicacion', 'Ubicación en almacén'),
        field('costoUnitario', 'Costo unitario (S/)', numeric: true),
        field('stockMinimo', 'Stock mínimo', numeric: true),
        field('stockObjetivo', 'Stock objetivo', numeric: true),
      ],
      if (isMove) ...[
        select<int>(
          'Material',
          material,
          {
            for (final m in widget.materials)
              m['id'] as int: m['nombre'] as String,
          },
          (v) => setState(() {
            material = v;
            salida = null;
          }),
        ),
        Text(
          'Disponible: ${qty(mat['stockActual'])} ${mat['unidad']}',
          style: const TextStyle(fontWeight: FontWeight.w700, color: teal),
        ),
        select<String>(
          'Tipo de movimiento',
          type,
          {...types}..removeWhere((k, _) => k == 'CONTEO' && !widget.api.admin),
          (v) => setState(() {
            type = v!;
            salida = null;
          }),
        ),
        if (type == 'DEVOLUCION')
          select<int>(
            'Salida de origen',
            salida,
            {
              for (final m in available)
                m['id'] as int:
                    '#${m['id']} · ${m['zona']} · pendiente ${qty(remaining(m))}',
            },
            (v) => setState(() => salida = v),
            key: ValueKey('salida-$material'),
          ),
        if (type == 'DEVOLUCION' && available.isEmpty)
          const Text(
            'Este material no tiene salidas pendientes de devolución.',
          ),
        field(
          'cantidad',
          type == 'CONTEO' ? 'Cantidad física contada' : 'Cantidad',
          numeric: true,
        ),
        if (type == 'SALIDA') ...[
          field('partida', 'Partida de destino'),
          field('zona', 'Zona de la obra'),
        ],
        field(
          'observacion',
          type == 'MERMA' ? 'Motivo de la merma' : 'Observación',
          required: type == 'MERMA',
        ),
      ],
      if (error != null)
        Text(
          error!,
          style: TextStyle(color: Theme.of(context).colorScheme.error),
        ),
    ];
    final title = switch (kind) {
      Entry.obra => 'Nueva obra',
      Entry.material => 'Nuevo material',
      Entry.movimiento => 'Registrar movimiento',
    };
    return PopScope(
      canPop: !busy,
      child: AlertDialog(
        insetPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 20),
        title: Text(title),
        content: SizedBox(
          width: 410,
          child: SingleChildScrollView(
            child: Form(
              key: form,
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  for (final w in children)
                    Padding(padding: const EdgeInsets.only(top: 13), child: w),
                ],
              ),
            ),
          ),
        ),
        actions: [
          TextButton(
            onPressed: busy ? null : () => Navigator.pop(context),
            child: const Text('Cancelar'),
          ),
          FilledButton(
            onPressed: busy ? null : submit,
            child: Text(busy ? 'Guardando…' : 'Guardar'),
          ),
        ],
      ),
    );
  }
}

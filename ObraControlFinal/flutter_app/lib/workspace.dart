import 'package:flutter/material.dart';

import 'api.dart';
import 'design.dart';
import 'entry_form.dart';
import 'gestion.dart';

const sections = ['Resumen', 'Materiales', 'Kardex'];
const icons = [
  Icons.space_dashboard_outlined,
  Icons.inventory_2_outlined,
  Icons.receipt_long_outlined,
];

class Workspace extends StatefulWidget {
  final ObraApi api;
  final List<Json> initial;
  final VoidCallback logout;
  const Workspace({
    super.key,
    required this.api,
    required this.initial,
    required this.logout,
  });
  @override
  State<Workspace> createState() => _WorkspaceState();
}

class _WorkspaceState extends State<Workspace> {
  late List<Json> works;
  Json? work;
  List<Json> materials = [], ledger = [];
  int section = 0, generation = 0;
  bool loading = false, onlyLow = false;
  String search = '', type = 'TODOS';
  int? filterId;
  String? error;
  @override
  void initState() {
    super.initState();
    works = widget.initial;
    if (works.isNotEmpty) {
      work = works.first;
      load();
    }
  }

  bool low(Json m) => m['stockActual'] <= m['stockMinimo'];
  Future<void> load() async {
    final ticket = ++generation;
    setState(() {
      loading = true;
      error = null;
    });
    try {
      final latest = await widget.api.list('obras');
      if (!mounted || ticket != generation) return;
      final current =
          latest.where((w) => w['id'] == work?['id']).firstOrNull ??
          latest.firstOrNull;
      final lists = current == null
          ? <List<Json>>[[], []]
          : await Future.wait([
              for (final s in ['materiales', 'movimientos'])
                widget.api.list('obras/${current['id']}/$s'),
            ]);
      if (mounted && ticket == generation) {
        setState(() {
          works = latest;
          work = current;
          materials = lists[0];
          ledger = lists[1];
          loading = false;
        });
      }
    } catch (e) {
      if (mounted && ticket == generation) {
        setState(() {
          error = e.toString();
          loading = false;
        });
      }
    }
  }

  void choose(Json w) {
    setState(() {
      work = w;
      materials = [];
      ledger = [];
      search = '';
      onlyLow = false;
      filterId = null;
      type = 'TODOS';
    });
    load();
  }

  Future<void> create(Entry kind) async {
    final result = await openEntry(
      context,
      widget.api,
      kind,
      obraId: work?['id'],
      materials: materials,
      ledger: ledger,
    );
    if (!mounted || result == null) return;
    ScaffoldMessenger.of(context)
        .showSnackBar(const SnackBar(content: Text('Registro guardado.')));
    if (kind == Entry.obra) {
      choose(result);
    } else {
      await load();
    }
  }

  void navigate(int i) => setState(() => section = i);
  void openLedger(int? id) => setState(() {
    section = 2;
    filterId = id;
    type = 'TODOS';
  });
  void openMaterials(bool alert) => setState(() {
    section = 1;
    onlyLow = alert;
    search = '';
  });
  Json? materialFor(int id) =>
      materials.where((m) => m['id'] == id).firstOrNull;
  Widget nav(bool wide) {
    if (!wide) {
      return NavigationBar(
        selectedIndex: section,
        onDestinationSelected: navigate,
        destinations: [
          for (var i = 0; i < 3; i++)
            NavigationDestination(icon: Icon(icons[i]), label: sections[i]),
        ],
      );
    }
    return Material(
      color: navy,
      child: Container(
        width: 210,
        padding: const EdgeInsets.fromLTRB(16, 28, 16, 20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Padding(padding: EdgeInsets.only(left: 5), child: Brand()),
            const SizedBox(height: 52),
            for (var i = 0; i < 3; i++)
              Padding(
                padding: const EdgeInsets.only(bottom: 6),
                child: ListTile(
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(12),
                  ),
                  selected: i == section,
                  selectedTileColor: mint,
                  selectedColor: navy,
                  textColor: Colors.white,
                  iconColor: Colors.white,
                  leading: Icon(icons[i]),
                  title: Text(
                    sections[i],
                    style: const TextStyle(fontWeight: FontWeight.w600),
                  ),
                  onTap: () => navigate(i),
                ),
              ),
            const Spacer(),
            const Divider(color: Color(0xff476268)),
            ListTile(
              contentPadding: const EdgeInsets.symmetric(horizontal: 8),
              leading: const Icon(Icons.logout, color: Colors.white),
              title: const Text(
                'Cerrar sesión',
                style: TextStyle(color: Colors.white),
              ),
              onTap: widget.logout,
            ),
          ],
        ),
      ),
    );
  }

  Widget toolbar(bool wide) => Wrap(
    alignment: WrapAlignment.spaceBetween,
    crossAxisAlignment: WrapCrossAlignment.center,
    spacing: 10,
    runSpacing: 8,
    children: [
      FilledButton.tonalIcon(
        icon: const Icon(Icons.grid_view),
        label: Text('Gestión · ${widget.api.role.toLowerCase()}'),
        onPressed: () async {
          await Navigator.push(
            context,
            MaterialPageRoute(
              builder: (_) => Gestion(api: widget.api, obra: work),
            ),
          );
          if (mounted) await load();
        },
      ),
      if (!wide)
        const Text(
          'ObraControl',
          style: TextStyle(
            fontSize: 21,
            fontWeight: FontWeight.w800,
            color: ink,
          ),
        ),
      Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          if (works.isNotEmpty)
            Flexible(
              child: PopupMenuButton<int>(
                tooltip: 'Seleccionar obra',
                onSelected: (id) =>
                    choose(works.firstWhere((w) => w['id'] == id)),
                itemBuilder: (_) => [
                  for (final w in works)
                    CheckedPopupMenuItem(
                      value: w['id'] as int,
                      checked: w['id'] == work?['id'],
                      child: Text(w['nombre']),
                    ),
                ],
                child: const Padding(
                  padding: EdgeInsets.symmetric(horizontal: 8, vertical: 12),
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      Icon(Icons.domain_outlined, color: teal),
                      SizedBox(width: 6),
                      Text(
                        'Mis obras',
                        style: TextStyle(
                          fontWeight: FontWeight.w700,
                          color: teal,
                        ),
                      ),
                      Icon(Icons.expand_more, color: teal),
                    ],
                  ),
                ),
              ),
            ),
          IconButton(
            tooltip: 'Actualizar datos',
            onPressed: loading ? null : load,
            icon: const Icon(Icons.refresh),
          ),
          if (!wide)
            IconButton(
              tooltip: 'Cerrar sesión',
              onPressed: widget.logout,
              icon: const Icon(Icons.logout),
            ),
        ],
      ),
      if (wide && widget.api.admin)
        OutlinedButton.icon(
          onPressed: () => create(Entry.obra),
          icon: const Icon(Icons.add_business_outlined),
          label: const Text('Nueva obra'),
        ),
    ],
  );
  Widget hero() => LayoutBuilder(
    builder: (context, box) {
      final art = box.maxWidth > 600;
      return Container(
        clipBehavior: Clip.antiAlias,
        decoration: BoxDecoration(
          color: navy,
          borderRadius: BorderRadius.circular(20),
        ),
        child: Stack(
          children: [
            if (art)
              Positioned(
                right: 0,
                top: 0,
                bottom: 0,
                width: box.maxWidth * .37,
                child: CustomPaint(painter: ElevationDraft()),
              ),
            Padding(
              padding: EdgeInsets.fromLTRB(
                24,
                24,
                art ? box.maxWidth * .38 : 24,
                24,
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const Text(
                    'OBRA SELECCIONADA',
                    style: TextStyle(
                      color: mint,
                      fontWeight: FontWeight.w700,
                      letterSpacing: 1.6,
                      fontSize: 11,
                    ),
                  ),
                  const SizedBox(height: 9),
                  Text(
                    work!['nombre'],
                    style: const TextStyle(
                      color: Colors.white,
                      fontSize: 30,
                      fontWeight: FontWeight.w800,
                      letterSpacing: -.9,
                    ),
                  ),
                  const SizedBox(height: 7),
                  Row(
                    children: [
                      const Icon(
                        Icons.location_on_outlined,
                        color: mint,
                        size: 16,
                      ),
                      const SizedBox(width: 5),
                      Expanded(
                        child: Text(
                          work!['direccion'],
                          style: const TextStyle(color: Color(0xffdfebe7)),
                        ),
                      ),
                    ],
                  ),
                ],
              ),
            ),
          ],
        ),
      );
    },
  );
  Widget action(Entry kind) =>
      widget.api.owner || (!widget.api.admin && kind != Entry.movimiento)
      ? const SizedBox.shrink()
      : FilledButton.icon(
          onPressed: kind == Entry.movimiento && materials.isEmpty
              ? null
              : () => create(kind),
          icon: const Icon(Icons.add),
          label: Text(
            kind == Entry.movimiento
                ? 'Registrar movimiento'
                : 'Nuevo material',
          ),
        );
  Widget stat(
    String label,
    int count,
    IconData icon,
    bool warn,
    VoidCallback onTap,
  ) => Material(
    color: warn ? const Color(0xffffeed7) : Colors.white,
    shape: RoundedRectangleBorder(
      side: BorderSide(color: warn ? const Color(0xffebcea5) : line),
      borderRadius: BorderRadius.circular(16),
    ),
    child: InkWell(
      borderRadius: BorderRadius.circular(16),
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Icon(icon, color: warn ? amber : teal),
            const SizedBox(height: 10),
            Text('$count', style: titleStyle),
            Text(
              label,
              style: TextStyle(
                color: warn ? amber : muted,
                fontWeight: FontWeight.w600,
              ),
            ),
          ],
        ),
      ),
    ),
  );
  List<Widget> summary() => [
    hero(),
    const SizedBox(height: 16),
    LayoutBuilder(
      builder: (context, box) {
        final cells = [
          stat(
            'Materiales',
            materials.length,
            icons[1],
            false,
            () => openMaterials(false),
          ),
          stat(
            'Stock bajo',
            materials.where(low).length,
            Icons.warning_amber_rounded,
            materials.any(low),
            () => openMaterials(true),
          ),
          stat(
            'Movimientos',
            ledger.length,
            icons[2],
            false,
            () => openLedger(null),
          ),
        ];
        return Wrap(
          spacing: 8,
          runSpacing: 8,
          children: [
            for (final w in cells)
              SizedBox(
                width: box.maxWidth < 310
                    ? box.maxWidth
                    : (box.maxWidth - 17) / 3,
                child: w,
              ),
          ],
        );
      },
    ),
    const SizedBox(height: 24),
    Wrap(
      alignment: WrapAlignment.spaceBetween,
      spacing: 12,
      runSpacing: 10,
      crossAxisAlignment: WrapCrossAlignment.center,
      children: [
        const Text('Últimos movimientos', style: titleStyle),
        action(Entry.movimiento),
      ],
    ),
    const SizedBox(height: 12),
    if (ledger.isEmpty)
      const Panel(Text('Todavía no hay movimientos en esta obra.'))
    else
      ledgerPanel(ledger.take(4)),
    Align(
      alignment: Alignment.centerLeft,
      child: TextButton.icon(
        onPressed: () => openLedger(null),
        icon: const Icon(Icons.arrow_forward),
        label: const Text('Ver kardex completo'),
      ),
    ),
    if (!isWide && widget.api.admin)
      Align(
        alignment: Alignment.centerLeft,
        child: OutlinedButton.icon(
          onPressed: () => create(Entry.obra),
          icon: const Icon(Icons.add_business),
          label: const Text('Nueva obra'),
        ),
      ),
  ];
  List<Widget> inventory() {
    final found = materials
        .where(
          (m) =>
              (!onlyLow || low(m)) &&
              '${m['codigo']} ${m['nombre']} ${m['ubicacion']}'
                  .toLowerCase()
                  .contains(search.trim().toLowerCase()),
        )
        .toList();
    return [
      ...heading('Materiales', Entry.material),
      TextFormField(
        key: ValueKey('buscar-${work?['id']}-$onlyLow'),
        initialValue: search,
        onChanged: (s) => setState(() => search = s),
        decoration: const InputDecoration(
          hintText: 'Buscar por nombre, código o ubicación',
          prefixIcon: Icon(Icons.search),
        ),
      ),
      const SizedBox(height: 8),
      Align(
        alignment: Alignment.centerLeft,
        child: FilterChip(
          label: const Text('Solo stock bajo'),
          selected: onlyLow,
          onSelected: (v) => setState(() {
            onlyLow = v;
            search = '';
          }),
        ),
      ),
      const SizedBox(height: 10),
      if (found.isEmpty) const Panel(Text('No hay materiales que mostrar.')),
      for (final m in found)
        Padding(
          padding: const EdgeInsets.only(bottom: 10),
          child: Panel(
            Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  m['codigo'],
                  style: const TextStyle(
                    color: teal,
                    fontSize: 12,
                    fontWeight: FontWeight.w800,
                    letterSpacing: 1,
                  ),
                ),
                const SizedBox(height: 6),
                Text(
                  m['nombre'],
                  style: const TextStyle(
                    fontSize: 19,
                    fontWeight: FontWeight.w700,
                    color: ink,
                  ),
                ),
                const SizedBox(height: 5),
                Text(
                  m['ubicacion'] ?? '',
                  style: const TextStyle(color: muted),
                ),
                const Divider(height: 24),
                Wrap(
                  spacing: 16,
                  runSpacing: 8,
                  crossAxisAlignment: WrapCrossAlignment.center,
                  children: [
                    Text(
                      '${qty(m['stockActual'])} ${m['unidad']}',
                      style: const TextStyle(
                        fontSize: 19,
                        fontWeight: FontWeight.w800,
                      ),
                    ),
                    Pill(low(m) ? 'Stock bajo' : 'En stock', warning: low(m)),
                  ],
                ),
                const SizedBox(height: 8),
                Text(
                  'Mínimo ${qty(m['stockMinimo'])} · Objetivo ${qty(m['stockObjetivo'])} · S/ ${(m['costoUnitario'] as num).toStringAsFixed(2)} por unidad',
                  style: const TextStyle(color: muted),
                ),
                if (low(m))
                  Text(
                    'Reposición hasta el objetivo: ${qty(m['stockObjetivo'] - m['stockActual'])} ${m['unidad']}',
                    style: const TextStyle(
                      color: amber,
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                const SizedBox(height: 10),
                OutlinedButton.icon(
                  onPressed: () => openLedger(m['id']),
                  icon: const Icon(Icons.receipt_long_outlined),
                  label: const Text('Ver kardex'),
                ),
              ],
            ),
          ),
        ),
    ];
  }

  List<Widget> heading(String title, Entry kind) => [
    Text(
      work!['nombre'],
      style: const TextStyle(color: teal, fontWeight: FontWeight.w700),
    ),
    const SizedBox(height: 6),
    Wrap(
      alignment: WrapAlignment.spaceBetween,
      spacing: 16,
      runSpacing: 10,
      crossAxisAlignment: WrapCrossAlignment.center,
      children: [
        Text(title, style: titleStyle),
        action(kind),
      ],
    ),
    const SizedBox(height: 18),
  ];
  Widget pick<T>(
    String name,
    T value,
    Map<T, String> options,
    ValueChanged<T?> handler,
  ) => SizedBox(
    width: 238,
    child: DropdownButtonFormField<T>(
      key: ValueKey('$name-$value'),
      isExpanded: true,
      initialValue: value,
      decoration: InputDecoration(labelText: name),
      items: [
        for (final o in options.entries)
          DropdownMenuItem(
            value: o.key,
            child: Text(o.value, overflow: TextOverflow.ellipsis),
          ),
      ],
      onChanged: handler,
    ),
  );
  List<Widget> kardex() {
    final found = ledger.where(
      (m) =>
          (filterId == null || m['materialId'] == filterId) &&
          (type == 'TODOS' || m['tipo'] == type),
    );
    return [
      ...heading('Kardex', Entry.movimiento),
      Wrap(
        spacing: 12,
        runSpacing: 12,
        children: [
          pick<int>('Material', filterId ?? 0, {
            0: 'Todos los materiales',
            for (final m in materials) m['id'] as int: m['nombre'] as String,
          }, (v) => setState(() => filterId = v == 0 ? null : v)),
          pick<String>('Tipo', type, {
            'TODOS': 'Todos los movimientos',
            ...types,
          }, (v) => setState(() => type = v!)),
        ],
      ),
      const SizedBox(height: 16),
      if (found.isEmpty)
        const Panel(Text('No hay movimientos con estos filtros.'))
      else
        ledgerPanel(found),
    ];
  }

  Widget ledgerPanel(Iterable<Json> rows) => Panel(
    Column(children: [for (final m in rows) movementTile(m)]),
    padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
  );
  Widget movementTile(Json m) {
    final material = materialFor(m['materialId']);
    final kind = m['tipo'];
    final unit = material?['unidad'] ?? '';
    return ExpansionTile(
      key: ValueKey(m['id']),
      tilePadding: const EdgeInsets.symmetric(horizontal: 5),
      childrenPadding: const EdgeInsets.fromLTRB(14, 0, 14, 16),
      expandedCrossAxisAlignment: CrossAxisAlignment.start,
      leading: CircleAvatar(
        backgroundColor: kind == 'MERMA'
            ? const Color(0xffffead0)
            : const Color(0xffe3f0e8),
        foregroundColor: kind == 'MERMA' ? amber : teal,
        child: Icon(typeIcons[kind], size: 20),
      ),
      title: Text(
        '${types[kind]} · ${qty(m['cantidad'])} $unit',
        style: const TextStyle(fontWeight: FontWeight.w700),
      ),
      subtitle: Text(material?['nombre'] ?? 'Material #${m['materialId']}'),
      children: [
        Align(
          alignment: Alignment.centerLeft,
          child: Text(
            'Saldo: ${qty(m['saldoAnterior'])} → ${qty(m['saldoPosterior'])} $unit',
            style: const TextStyle(fontWeight: FontWeight.w700, color: teal),
          ),
        ),
        Text('${stamp(m['fecha'])} · ${m['registradoPor']}'),
        if (m['partida'] != null) Text('Partida: ${m['partida']}'),
        if (m['zona'] != null) Text('Zona: ${m['zona']}'),
        if (m['observacion'] != null) Text(m['observacion']),
        if (m['salidaId'] != null) Text('Salida de origen #${m['salidaId']}'),
      ],
    );
  }

  bool get isWide => MediaQuery.sizeOf(context).width >= 850;
  @override
  Widget build(BuildContext context) {
    final wide = isWide;
    final body = ListView(
      key: PageStorageKey('obra-${work?['id']}-$section'),
      padding: EdgeInsets.all(wide ? 32 : 16),
      children: [
        Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 1080),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                toolbar(wide),
                const SizedBox(height: 16),
                if (loading)
                  const LinearProgressIndicator()
                else if (error != null)
                  Panel(
                    Column(
                      children: [
                        Text(error!),
                        const SizedBox(height: 12),
                        OutlinedButton(
                          onPressed: load,
                          child: const Text('Reintentar'),
                        ),
                      ],
                    ),
                  )
                else if (work == null)
                  Panel(
                    Column(
                      children: [
                        const Text('Aún no tienes obras registradas.'),
                        const SizedBox(height: 12),
                        if (widget.api.admin)
                          FilledButton(
                            onPressed: () => create(Entry.obra),
                            child: const Text('Crear primera obra'),
                          ),
                      ],
                    ),
                  )
                else
                  ...switch (section) {
                    0 => summary(),
                    1 => inventory(),
                    _ => kardex(),
                  },
              ],
            ),
          ),
        ),
      ],
    );
    return Scaffold(
      bottomNavigationBar: wide ? null : nav(false),
      body: SafeArea(
        child: Row(
          children: [
            if (wide) nav(true),
            Expanded(child: body),
          ],
        ),
      ),
    );
  }
}

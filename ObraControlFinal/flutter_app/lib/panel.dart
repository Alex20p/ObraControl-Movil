import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:intl/intl.dart';

typedef Datos = Map<String, dynamic>;

class Panel extends StatefulWidget {
  final Datos? catalogo;
  const Panel({super.key, this.catalogo});
  @override
  State<Panel> createState() => _Panel();
}

class _Panel extends State<Panel> {
  static const canal = MethodChannel('obra');
  Datos ses = {}, config = {}, info = {};
  String id = '', grupo = '', material = '', tipo = '';
  bool historial = false, esperando = false, cargando = false;
  int lectura = 0;
  Datos get menu => config['menu'][ses['rol']];
  List get obras => ses['obras'] ?? [];
  List get barras => menu['tabs'];
  bool get grande => ses['grande'] == true;
  bool get noche =>
      ses['modo'] == 'OSCURO' ||
      (ses['modo'] == 'SISTEMA' &&
          MediaQuery.platformBrightnessOf(context) == Brightness.dark);
  Color get azul => noche ? const Color(0xff89b7ff) : const Color(0xff1856be);
  Color get papel => noche ? const Color(0xff191c22) : Colors.white;
  Color get tinta => noche ? const Color(0xfff5f6fa) : const Color(0xff0f172a);
  Color get gris => ses['contraste'] == true
      ? tinta
      : noche
      ? const Color(0xffc2cad9)
      : const Color(0xff475569);
  Color get borde => ses['contraste'] == true
      ? gris
      : noche
      ? const Color(0xff444d60)
      : const Color(0xffc6d3e4);
  Color get tenue => noche ? const Color(0xff203451) : const Color(0xffe5efff);
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) async {
      config =
          widget.catalogo ??
          jsonDecode(await rootBundle.loadString('assets/panel.json'));
      if (mounted) abrir('Acceso');
    });
  }

  Future<void> leer() async {
    final actual = ++lectura;
    if (id.isEmpty) return;
    setState(() {
      cargando = true;
    });
    Datos result;
    try {
      result = jsonDecode(
        await canal.invokeMethod(historial ? 'historial' : 'resumen', id),
      );
    } catch (_) {
      result = {'error': true};
    }
    if (mounted && actual == lectura) {
      setState(() {
        info = result;
        cargando = false;
      });
    }
  }

  Future<void> abrir(String op) async {
    if (esperando) return;
    if (op == 'Inicio' || op == 'Kardex' || op == 'Elegir') {
      setState(() {
        if (op == 'Elegir') id = '';
        historial = op == 'Kardex';
        grupo = '';
        material = '';
        tipo = '';
        info = {};
        lectura++;
        cargando = false;
      });
      return leer();
    }
    esperando = true;
    String? out;
    try {
      out = await canal.invokeMethod<String>(op, id);
    } on PlatformException {
      if (mounted) {
        setState(() {
          info = {'error': true};
        });
      }
      return;
    } finally {
      esperando = false;
    }
    if (!mounted) return;
    if (out == null) {
      if (ses['rol'] == null) SystemNavigator.pop();
      return;
    }
    final Datos datos = jsonDecode(out);
    final siguiente = datos['abrir'] ?? '';
    setState(() {
      ses = datos;
      if (!obras.any((o) => o['id'] == id) || siguiente == 'Elegir') {
        id = '';
        grupo = '';
        info = {};
        historial = false;
      }
    });
    if (siguiente != '' && siguiente != 'Elegir') {
      await abrir(siguiente);
      return;
    }
    if (id.isNotEmpty) leer();
  }

  Widget txt(String t, [double size = 14, bool bold = false, Color? c]) => Text(
    t,
    style: TextStyle(
      fontSize: size,
      color: c ?? tinta,
      fontWeight: bold ? FontWeight.w600 : FontWeight.w400,
    ),
  );
  Widget box(
    Widget child, {
    VoidCallback? tap,
    Color? color,
    double pad = 13,
  }) => Material(
    color: color ?? papel,
    clipBehavior: Clip.antiAlias,
    shape: RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(16),
      side: BorderSide(color: borde),
    ),
    child: InkWell(
      onTap: tap,
      child: Padding(padding: EdgeInsets.all(pad), child: child),
    ),
  );
  Widget ico(String name, [double size = 22, Color? color]) => Icon(
    iconos[config['icons'][name] ?? name] ?? Icons.folder,
    size: size,
    color: color ?? azul,
  );
  Widget boton(String name, String label, String op) => TextButton.icon(
    onPressed: () => abrir(op),
    icon: ico(name, 17),
    label: txt(label, 13, true, azul),
    style: TextButton.styleFrom(
      backgroundColor: tenue,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
    ),
  );
  Widget fila(List<Widget> children) => Row(spacing: 9, children: children);
  Widget cabecera() {
    if (id.isEmpty) {
      return fila([
        Expanded(child: txt('Mis obras', 23, true)),
        IconButton(
          tooltip: 'Mi perfil',
          onPressed: () => abrir('Mi perfil'),
          icon: ico('account_circle', 27),
        ),
      ]);
    }
    final obra = obras.firstWhere((o) => o['id'] == id);
    return fila([
      Expanded(
        child: InkWell(
          onTap: () => abrir('Elegir'),
          child: fila([
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  txt(obra['nombre'], 14, true),
                  txt('${ses["empresa"]}  ·  Cambiar obra', 11, false, gris),
                ],
              ),
            ),
            ico('arrow_drop_down', 19, gris),
          ]),
        ),
      ),
      IconButton(
        tooltip: 'Notificaciones',
        onPressed: () => abrir('Notificaciones'),
        icon: Badge(
          isLabelVisible: (info['avisos'] ?? 0) > 0,
          child: ico('notifications', 21, gris),
        ),
      ),
      IconButton(
        tooltip: 'Mi perfil',
        onPressed: () => abrir('Mi perfil'),
        icon: ico('account_circle', 26),
      ),
    ]);
  }

  List<Widget> elegir() => [
    fila([ico('business'), Expanded(child: txt(ses['empresa'], 17, true))]),
    fila([
      Expanded(child: txt('Elige una obra', 16, true)),
      boton('refresh', 'Actualizar', 'Actualizar'),
    ]),
    for (final o in obras)
      box(
        fila([
          ico('apartment'),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              spacing: 4,
              children: [
                txt(o['nombre'], 16, true),
                txt(o['direccion'], 13, false, gris),
              ],
            ),
          ),
          ico('chevron_right'),
        ]),
        tap: () {
          setState(() {
            id = o['id'];
            info = {};
          });
          leer();
        },
      ),
    if (obras.isEmpty)
      box(
        ses['rol'] == 'ADMINISTRADOR'
            ? Column(
                children: [
                  txt('Empieza con tu primera obra', 17, true),
                  boton('business', 'Ir a Obras', 'Obras'),
                ],
              )
            : txt(
                'Aún no tienes obras asignadas. Pide al administrador que te asigne una obra.',
              ),
      ),
  ];
  Widget portada() {
    final pedidos = ses['rol'] == 'ALMACENERO';
    final valor = info[pedidos ? 'pendientes' : 'avance'];
    return GestureDetector(
      onTap: () => abrir('Panel de obra'),
      child: Container(
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(22),
          color: const Color(0xff164696),
          image: DecorationImage(
            image: AssetImage(noche ? 'assets/noche.png' : 'assets/plano.png'),
            fit: BoxFit.fill,
          ),
        ),
        padding: const EdgeInsets.all(17),
        alignment: Alignment.centerLeft,
        child: FractionallySizedBox(
          widthFactor: .59,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            spacing: 7,
            children: [
              txt(
                valor == null
                    ? 'Resumen de la obra'
                    : pedidos
                    ? 'Solicitudes pendientes'
                    : 'Avance de la obra',
                15,
                true,
                Colors.white,
              ),
              if (valor != null)
                txt(
                  pedidos
                      ? '$valor'
                      : '${NumberFormat("0.##").format(valor)} %',
                  32,
                  true,
                  Colors.white,
                ),
              if (!pedidos && valor is num)
                LinearProgressIndicator(
                  value: (valor / 100).clamp(0, 1),
                  color: Colors.white,
                  backgroundColor: Colors.white30,
                ),
              FilledButton(
                onPressed: () => abrir('Panel de obra'),
                style: FilledButton.styleFrom(
                  backgroundColor: noche
                      ? const Color(0xff2363da)
                      : Colors.white,
                  padding: const EdgeInsets.symmetric(horizontal: 12),
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(10),
                  ),
                ),
                child: txt(
                  'Ver resumen  ›',
                  13,
                  true,
                  noche ? Colors.white : const Color(0xff123f97),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget rapido(String t) => Expanded(
    child: box(
      fila([
        CircleAvatar(radius: 17, backgroundColor: tenue, child: ico(t, 20)),
        Expanded(
          child: txt(t == 'Dar acceso al equipo' ? 'Dar acceso' : t, 13, true),
        ),
      ]),
      tap: () => abrir(t),
      pad: 10,
    ),
  );
  List<Widget> inicio() {
    final List ops = menu['fast'];
    return [
      Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          txt('Inicio', 23, true),
          txt(menu['label'], 13, false, gris),
        ],
      ),
      portada(),
      txt('Accesos rápidos', 16, true),
      for (int i = 0; i < ops.length; i += 2)
        IntrinsicHeight(
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            spacing: 8,
            children: [
              rapido(ops[i]),
              if (i + 1 < ops.length) rapido(ops[i + 1]),
            ],
          ),
        ),
      txt('Secciones', 16, true),
      for (final g in menu['groups'])
        box(
          Column(
            children: [
              InkWell(
                onTap: () => setState(() {
                  grupo = grupo == g['title'] ? '' : g['title'];
                }),
                child: Padding(
                  padding: const EdgeInsets.all(13),
                  child: fila([
                    ico(g['icon']),
                    Expanded(child: txt(g['title'], 16, true)),
                    ico(
                      grupo == g['title'] ? 'expand_less' : 'expand_more',
                      22,
                      gris,
                    ),
                  ]),
                ),
              ),
              if (grupo == g['title'])
                for (final t in g['items'])
                  ListTile(
                    onTap: () => abrir(t),
                    title: txt(
                      t == 'Kardex'
                          ? 'Historial de movimientos'
                          : t == 'Materiales'
                          ? 'Inventario'
                          : t,
                    ),
                    trailing: ico('chevron_right'),
                  ),
            ],
          ),
          pad: 0,
        ),
    ];
  }

  String medida(dynamic x) =>
      x is num ? NumberFormat('#,##0.###', 'es_PE').format(x) : '';
  String fecha(dynamic t) {
    final d = DateTime.tryParse('$t');
    return d == null
        ? ''
        : DateFormat('dd/MM/yyyy · HH:mm').format(d.isUtc ? d.subtract(const Duration(hours: 5)) : d);
  }

  String seguro(dynamic t) =>
      t == null || RegExp(r'^[\w-]{22,}$').hasMatch('$t') ? '' : '$t';
  Widget filtro(
    Map<String, String> opciones,
    String valor,
    ValueChanged<String> cambiar,
  ) => Expanded(
    child: DropdownButton<String>(
      isExpanded: true,
      value: opciones.containsKey(valor) ? valor : '',
      items: [
        for (final o in opciones.entries)
          DropdownMenuItem(
            value: o.key,
            child: Text(
              o.value,
              overflow: TextOverflow.ellipsis,
              style: TextStyle(color: tinta, fontSize: 13),
            ),
          ),
      ],
      dropdownColor: papel,
      onChanged: (x) => setState(() => cambiar(x!)),
    ),
  );
  List<Widget> movimientos() {
    final materiales = {for (final m in info['materiales'] ?? []) m['id']: m};
    final filas = [
      for (final x in info['filas'] ?? [])
        if ((tipo == '' || x['tipo'] == tipo) &&
            (material == '' || material == x['materialId'].toString()))
          x,
    ];
    return [
      Wrap(
        alignment: WrapAlignment.spaceBetween,
        children: [
          boton('arrow_back', 'Volver', 'Inicio'),
          boton('refresh', 'Actualizar', 'Kardex'),
        ],
      ),
      txt('Historial de movimientos', 21, true),
      fila([
        filtro(
          {
            '': 'Todos los materiales',
            for (final m in materiales.values) m['id'].toString(): m['nombre'],
          },
          material,
          (x) => material = x,
        ),
        filtro({'': 'Todos los tipos', ...tipos}, tipo, (x) => tipo = x),
      ]),
      if (filas.isEmpty && !cargando) txt('Sin movimientos para mostrar.'),
      for (final x in filas)
        box(
          ExpansionTile(
            tilePadding: EdgeInsets.zero,
            shape: const Border(),
            title: txt(
              materiales[x['materialId']]?['nombre'] ?? 'Material',
              16,
              true,
            ),
            subtitle: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                txt(
                  '${tipos[x["tipo"]]} · ${medida(x["cantidad"])} ${materiales[x["materialId"]]?["unidad"] ?? ""}',
                  14,
                  true,
                  azul,
                ),
                txt(fecha(x['fecha']), 12, false, gris),
                txt(
                  'Saldo de ${medida(x["saldoAnterior"])} a ${medida(x["saldoPosterior"])}',
                  13,
                  false,
                  gris,
                ),
              ],
            ),
            children: [
              for (final a in [
                'partida',
                'zona',
                'observacion',
                'registradoPor',
              ])
                if (seguro(x[a]).isNotEmpty) txt(seguro(x[a])),
            ],
          ),
        ),
    ];
  }

  Widget nav() => Row(
    children: [
      for (final t in barras)
        Expanded(
          child: InkWell(
            onTap: () => abrir(t),
            child: Padding(
              padding: const EdgeInsets.symmetric(vertical: 9),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Container(
                    width: 48,
                    height: 29,
                    decoration: BoxDecoration(
                      borderRadius: BorderRadius.circular(18),
                      color: t == (historial ? 'Kardex' : 'Inicio')
                          ? azul
                          : null,
                    ),
                    child: ico(
                      t,
                      20,
                      t == (historial ? 'Kardex' : 'Inicio') ? papel : gris,
                    ),
                  ),
                  const SizedBox(height: 4),
                  txt(
                    t == 'Evidencias' ? 'Fotos' : t,
                    11,
                    true,
                    t == (historial ? 'Kardex' : 'Inicio') ? azul : gris,
                  ),
                ],
              ),
            ),
          ),
        ),
    ],
  );
  @override
  Widget build(BuildContext context) {
    if (ses['rol'] == null) {
      return Scaffold(
        body: Center(
          child: info['error'] == true
              ? TextButton(
                  onPressed: () => abrir('Acceso'),
                  child: const Text('Reintentar'),
                )
              : const SizedBox(width: 175, child: LinearProgressIndicator()),
        ),
      );
    }
    return PopScope(
      canPop: id.isEmpty,
      onPopInvokedWithResult: (did, _) {
        if (!did) abrir(historial ? 'Inicio' : 'Elegir');
      },
      child: MediaQuery(
        data: MediaQuery.of(context).copyWith(
          textScaler: TextScaler.linear(
            MediaQuery.textScalerOf(context).scale(1) * (grande ? 1.18 : 1),
          ),
        ),
        child: Theme(
          data: ThemeData(
            useMaterial3: true,
            brightness: noche ? Brightness.dark : Brightness.light,
            colorSchemeSeed: azul,
          ),
          child: Scaffold(
            backgroundColor: noche
                ? const Color(0xff0c0e12)
                : const Color(0xffe9eff7),
            bottomNavigationBar: id.isEmpty
                ? null
                : Material(
                    color: papel,
                    child: SafeArea(top: false, child: nav()),
                  ),
            body: SafeArea(
              child: Column(
                children: [
                  Container(
                    color: papel,
                    padding: const EdgeInsets.symmetric(
                      horizontal: 16,
                      vertical: 8,
                    ),
                    child: cabecera(),
                  ),
                  if (cargando) const LinearProgressIndicator(),
                  Expanded(
                    child: ListView(
                      key: ValueKey('$id$historial'),
                      padding: const EdgeInsets.all(16),
                      children: [
                        for (final child in [
                          if (info['error'] == true)
                            TextButton(
                              onPressed: leer,
                              child: txt(
                                'Sin conexión. Reintentar',
                                14,
                                true,
                                azul,
                              ),
                            ),
                          ...id.isEmpty
                              ? elegir()
                              : historial
                              ? movimientos()
                              : inicio(),
                        ])
                          Padding(
                            padding: const EdgeInsets.only(bottom: 11),
                            child: child,
                          ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

const tipos = {
  'SALIDA': 'Salida',
  'INGRESO': 'Ingreso',
  'CONTEO': 'Conteo',
  'MERMA': 'Merma',
  'DEVOLUCION': 'Devolución',
};
const iconos = <String, IconData>{
  'account_circle': Icons.account_circle,
  'arrow_back': Icons.arrow_back,
  'arrow_drop_down': Icons.arrow_drop_down,
  'insights': Icons.insights,
  'refresh': Icons.refresh,
  'person_add': Icons.person_add,
  'assignment': Icons.assignment,
  'group': Icons.group,
  'apartment': Icons.apartment,
  'folder': Icons.folder,
  'expand_more': Icons.expand_more,
  'forum': Icons.forum,
  'swap_vert': Icons.swap_vert,
  'bar_chart': Icons.bar_chart,
  'chevron_right': Icons.chevron_right,
  'business': Icons.business,
  'photo_camera': Icons.photo_camera,
  'dashboard': Icons.dashboard,
  'inventory_2': Icons.inventory_2,
  'payments': Icons.payments,
  'expand_less': Icons.expand_less,
  'check': Icons.check,
  'close': Icons.close,
  'history': Icons.history,
  'notifications': Icons.notifications,
};

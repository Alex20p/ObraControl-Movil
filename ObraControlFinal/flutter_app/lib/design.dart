import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

const navy = Color(0xff142e36),
    teal = Color(0xff086859),
    paper = Color(0xfff3f5f2);
const ink = Color(0xff152f35),
    muted = Color(0xff4b6265),
    line = Color(0xffd4dfdb);
const mint = Color(0xffabe8bc), amber = Color(0xff854300);
final _quantity = NumberFormat('#,##0.###', 'es_PE');
String qty(num n) => _quantity.format(n);
const types = {
  'INGRESO': 'Ingreso',
  'SALIDA': 'Salida',
  'MERMA': 'Merma',
  'DEVOLUCION': 'Devolución',
  'CONTEO': 'Conteo',
};
const typeIcons = {
  'INGRESO': Icons.south_west,
  'SALIDA': Icons.north_east,
  'MERMA': Icons.remove_circle_outline,
  'DEVOLUCION': Icons.keyboard_return,
  'CONTEO': Icons.fact_check_outlined,
};
String stamp(String raw) {
  final d = DateTime.parse(raw).toLocal();
  final months = [
    'ene',
    'feb',
    'mar',
    'abr',
    'may',
    'jun',
    'jul',
    'ago',
    'sep',
    'oct',
    'nov',
    'dic',
  ];
  return '${d.day} ${months[d.month - 1]} ${d.year} · ${d.hour.toString().padLeft(2, '0')}:${d.minute.toString().padLeft(2, '0')}';
}

ThemeData appTheme() {
  final scheme = ColorScheme.fromSeed(seedColor: teal).copyWith(
    primary: teal,
    onPrimary: Colors.white,
    surface: Colors.white,
    onSurface: ink,
    outline: muted,
  );
  final shape = RoundedRectangleBorder(borderRadius: BorderRadius.circular(12));
  return ThemeData(
    useMaterial3: true,
    colorScheme: scheme,
    fontFamily: 'Roboto',
    scaffoldBackgroundColor: paper,
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        minimumSize: const Size(48, 48),
        shape: shape,
        textStyle: const TextStyle(fontSize: 15, fontWeight: FontWeight.w700),
      ),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
        minimumSize: const Size(48, 48),
        foregroundColor: teal,
        side: const BorderSide(color: teal),
        shape: shape,
      ),
    ),
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: Colors.white,
      border: OutlineInputBorder(borderRadius: BorderRadius.circular(12)),
      enabledBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(12),
        borderSide: const BorderSide(color: Color(0xff8c9f9c)),
      ),
    ),
    navigationBarTheme: const NavigationBarThemeData(
      backgroundColor: Colors.white,
      indicatorColor: Color(0xffcdeed9),
    ),
  );
}

const titleStyle = TextStyle(
  fontSize: 26,
  fontWeight: FontWeight.w800,
  color: ink,
  letterSpacing: -.7,
);

class Brand extends StatelessWidget {
  const Brand({super.key});
  @override
  Widget build(BuildContext context) => const Row(
    mainAxisSize: MainAxisSize.min,
    children: [
      DecoratedBox(
        decoration: BoxDecoration(
          color: mint,
          borderRadius: BorderRadius.all(Radius.circular(9)),
        ),
        child: Padding(
          padding: EdgeInsets.all(7),
          child: Icon(Icons.apartment_rounded, color: navy, size: 24),
        ),
      ),
      SizedBox(width: 10),
      Flexible(
        child: FittedBox(
          fit: BoxFit.scaleDown,
          child: Text(
            'ObraControl',
            style: TextStyle(
              color: Colors.white,
              fontWeight: FontWeight.w800,
              fontSize: 21,
              letterSpacing: -.7,
            ),
          ),
        ),
      ),
    ],
  );
}

class Panel extends StatelessWidget {
  final Widget child;
  final EdgeInsets padding;
  const Panel(this.child, {super.key, this.padding = const EdgeInsets.all(18)});
  @override
  Widget build(BuildContext context) => Material(
    color: Colors.white,
    shape: RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(18),
      side: const BorderSide(color: line),
    ),
    clipBehavior: Clip.antiAlias,
    child: Padding(padding: padding, child: child),
  );
}

class Pill extends StatelessWidget {
  final String text;
  final bool warning;
  const Pill(this.text, {super.key, this.warning = false});
  @override
  Widget build(BuildContext context) => DecoratedBox(
    decoration: BoxDecoration(
      color: warning ? const Color(0xffffe9c5) : const Color(0xffdff1e6),
      borderRadius: BorderRadius.circular(20),
    ),
    child: Padding(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
      child: Text(
        text,
        style: TextStyle(
          color: warning ? amber : teal,
          fontSize: 12,
          fontWeight: FontWeight.w700,
        ),
      ),
    ),
  );
}

// Architectural elevation drawn in logical coordinates so it scales across targets.
class ElevationDraft extends CustomPainter {
  const ElevationDraft();
  @override
  void paint(Canvas c, Size size) {
    c.save();
    c.clipRect(Offset.zero & size);
    final s = math.min(size.width / 360, size.height / 180);
    c.translate(size.width - 360 * s, (size.height - 180 * s) / 2);
    c.scale(s);
    final p = Paint()
      ..color = const Color(0xff83b8a9)
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.4;
    void seg(double x, double y, double a, double b) {
      c.drawLine(Offset(x, y), Offset(a, b), p);
    }

    void box(double x, double y, double w, double h) {
      c.drawRect(Rect.fromLTWH(x, y, w, h), p);
    }

    p.color = const Color(0xff375857);
    for (double x = 0; x < 360; x += 18) {
      seg(x, 0, x, 180);
    }
    for (double y = 0; y < 180; y += 18) {
      seg(0, y, 360, y);
    }
    p.color = const Color(0xff88b9a8);
    for (var floor = 0; floor < 4; floor++) {
      final y = 60.0 + floor * 22;
      box(44, y, 164, 4);
      for (double x = 49; x < 200; x += 30) {
        box(x, y + 4, 4, 18);
      }
    }
    box(74, 48, 103, 12);
    seg(22, 149, 345, 149);
    for (double y = 37; y < 145; y += 16) {
      box(256, y, 12, 16);
      seg(256, y, 268, y + 16);
    }
    box(198, 31, 133, 6);
    seg(209, 31, 260, 11);
    seg(260, 11, 318, 31);
    seg(260, 11, 260, 31);
    seg(313, 37, 313, 74);
    seg(313, 74, 309, 78);
    seg(309, 78, 305, 74);
    p.color = const Color(0xff5c8980);
    seg(44, 161, 208, 161);
    seg(44, 157, 44, 165);
    seg(208, 157, 208, 165);
    c.restore();
  }

  @override
  bool shouldRepaint(ElevationDraft oldDelegate) => false;
}

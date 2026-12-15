import 'dart:convert';
import 'dart:io';

import 'package:flutter/services.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:obracontrol/panel.dart';

void main() {
  const ch = MethodChannel('obra');
  for (final rol in ['ADMINISTRADOR', 'ALMACENERO', 'PROPIETARIO']) {
    testWidgets('Selector, permisos, historial y perfil de $rol', (t) async {
      t.view.physicalSize = const Size(360, 800);
      t.view.devicePixelRatio = 1;
      addTearDown(() {
        t.view.resetPhysicalSize();
        t.view.resetDevicePixelRatio();
      });
      final llamadas = <String>[];
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
          .setMockMethodCallHandler(ch, (call) async {
            llamadas.add(call.method);
            if (call.method == 'resumen')
              return jsonEncode({'avance': 62, 'pendientes': 2});
            if (call.method == 'historial')
              return jsonEncode({
                'filas': [
                  {
                    'materialId': 1,
                    'cantidad': 12,
                    'tipo': 'SALIDA',
                    'saldoAnterior': 24,
                    'saldoPosterior': 12,
                  },
                ],
                'materiales': [
                  {'id': 1, 'nombre': 'Cemento', 'unidad': 'bolsas'},
                ],
              });
            return jsonEncode({
              'empresa': 'Constructora',
              'rol': rol,
              'obras': [
                {'id': '1', 'nombre': 'Brisas', 'direccion': 'Pimentel'},
              ],
              'abrir': call.method == 'Acceso' ? 'Elegir' : '',
              'modo': call.method == 'Mi perfil' ? 'OSCURO' : 'CLARO',
              'grande': call.method == 'Mi perfil',
            });
          });
      final asset = jsonDecode(File('assets/panel.json').readAsStringSync());
      await t.pumpWidget(MaterialApp(home: Panel(catalogo: asset)));
      await t.pumpAndSettle();
      expect(find.text('Mis obras'), findsOneWidget);
      await t.tap(find.text('Brisas'));
      await t.pumpAndSettle();
      expect(find.text('Accesos rápidos'), findsOneWidget);
      expect(
        find.text('Dar acceso'),
        rol == 'ADMINISTRADOR' ? findsOneWidget : findsNothing,
      );
      expect(
        find.text('Materiales'),
        rol == 'PROPIETARIO' ? findsNothing : findsOneWidget,
      );
      if (rol == 'ALMACENERO') {
        await t.tap(find.text('Kardex'));
        await t.pumpAndSettle();
        expect(find.text('Cemento'), findsOneWidget);
        await t.tap(find.text('Volver'));
        await t.pumpAndSettle();
      }
      await t.tap(find.byTooltip('Mi perfil'));
      await t.pumpAndSettle();
      expect(llamadas, contains('Mi perfil'));
    });
  }
}

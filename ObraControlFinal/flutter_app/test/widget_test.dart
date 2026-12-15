import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:obracontrol/api.dart';
import 'package:obracontrol/design.dart';
import 'package:obracontrol/main.dart';
import 'package:obracontrol/workspace.dart';

void main() {
  testWidgets('El ingreso exige contraseña', (t) async {
    await t.pumpWidget(const ObraControl());
    await t.tap(find.text('Ingresar'));
    await t.pump();
    expect(find.text('Ingresa el usuario y la contraseña.'), findsOneWidget);
  });
  for (final width in [360.0, 1280.0]) {
    testWidgets('Inventario, alerta y kardex en ancho $width', (t) async {
      t.view.devicePixelRatio = 1;
      t.view.physicalSize = Size(width, 850);
      addTearDown(t.view.reset);
      final obra = {
        'id': 1,
        'nombre': 'Residencial Los Algarrobos',
        'direccion': 'Chiclayo',
      };
      final material = {
        'id': 2,
        'codigo': 'ACE-001',
        'nombre': 'Acero corrugado',
        'ubicacion': 'Patio',
        'stockActual': 13,
        'stockMinimo': 15,
        'stockObjetivo': 50,
        'costoUnitario': 39,
        'unidad': 'varillas',
      };
      final movement = {
        'id': 3,
        'materialId': 2,
        'tipo': 'CONTEO',
        'cantidad': 13,
        'saldoAnterior': 13,
        'saldoPosterior': 13,
        'fecha': '2026-12-02T12:00:00-05:00',
        'registradoPor': 'jefatura',
      };
      final api = ObraApi(
        testUid: "uid",
        testToken: (_) async => "tok",
        transport: MockClient(
          (r) async => http.Response.bytes(
            utf8.encode(
              jsonEncode(switch (r.url.pathSegments.last) {
                'me' => {'uid': 'uid', 'rol': 'ADMINISTRADOR'},
                'obras' => [obra],
                'materiales' => [material],
                _ => [movement],
              }),
            ),
            200,
          ),
        ),
      );
      await api.login('usuario', 'prueba');
      addTearDown(api.close);
      await t.pumpWidget(
        MaterialApp(
          theme: appTheme(),
          home: Workspace(api: api, initial: [obra], logout: () {}),
        ),
      );
      await t.pumpAndSettle();
      expect(find.text('Residencial Los Algarrobos'), findsOneWidget);
      await t.tap(find.text('Stock bajo'));
      await t.pumpAndSettle();
      expect(find.text('13 varillas'), findsOneWidget);
      await t.ensureVisible(find.text('Ver kardex'));
      await t.pumpAndSettle();
      await t.tap(find.text('Ver kardex'));
      await t.pumpAndSettle();
      await t.ensureVisible(find.text('Conteo · 13 varillas'));
      await t.pumpAndSettle();
      await t.tap(find.text('Conteo · 13 varillas'));
      await t.pumpAndSettle();
      expect(find.text('Saldo: 13 → 13 varillas'), findsOneWidget);
      expect(t.takeException(), isNull);
    });
  }
}

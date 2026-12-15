import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:obracontrol/api.dart';

void main() {
  for (final role in [
    'ADMINISTRADOR',
    'ALMACENERO',
    'PROPIETARIO',
    'INVALIDO',
  ]) {
    test('Perfil y renovación $role', () async {
      final api = ObraApi(
        testUid: 'prueba',
        testToken: (refresh) async => refresh ? 'nuevo' : 'anterior',
        transport: MockClient((req) async {
          expect(req.url.path, '/api/auth/me');
          if (req.headers['Authorization'] == 'Bearer anterior') {
            return http.Response('', 401);
          }
          expect(req.headers['Authorization'], 'Bearer nuevo');
          return http.Response(jsonEncode({'uid': 'prueba', 'rol': role}), 200);
        }),
      );
      if (role == 'INVALIDO') {
        await expectLater(api.login('a', 'b'), throwsA(isA<ApiError>()));
      } else {
        await api.login('a', 'b');
        expect(api.role, role);
      }
      api.close();
    });
  }
}

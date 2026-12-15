import 'dart:convert';
import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:obracontrol/api.dart';

void main() {
  final run = Platform.environment['QA_RUN'];
  if (run == null) return;
  for (final role in ['ADMINISTRADOR', 'ALMACENERO', 'PROPIETARIO']) {
    test('Flutter API $role', () async {
      final email = '${role.toLowerCase()}-$run@example.org';
      final res = await http.post(
        Uri.parse(
          'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=demo',
        ),
        headers: {'Content-Type': 'application/json'},
        body: jsonEncode({
          'email': email,
          'password': Platform.environment['QA_PASS'],
          'returnSecureToken': true,
        }),
      );
      expect(res.statusCode, 200);
      final data = jsonDecode(res.body);
      final api = ObraApi(
        url: 'http://127.0.0.1:18186/api',
        testUid: data['localId'],
        testToken: (_) async => data['idToken'],
      );
      addTearDown(api.close);
      await api.login(email, '');
      expect(api.role, role);
      expect((await api.list('obras')).length, api.admin ? 2 : 1);
      await api.send('obras/1/dashboard');
    });
  }
}

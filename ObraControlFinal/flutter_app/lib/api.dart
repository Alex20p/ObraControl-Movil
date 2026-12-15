import 'package:google_sign_in/google_sign_in.dart';

import 'dart:async';
import 'dart:convert';

import 'package:firebase_auth/firebase_auth.dart';
import 'package:firebase_messaging/firebase_messaging.dart';
import 'package:flutter/foundation.dart';
import 'package:http/http.dart' as http;

typedef Json = Map<String, dynamic>;

class ApiError implements Exception {
  final String message;
  const ApiError(this.message);
  @override
  String toString() => message;
}

class ObraApi {
  final http.Client client;
  final String base;
  final VoidCallback? onSessionExpired;
  final Future<String?> Function(bool)? testToken;
  final String? testUid;
  String? uid;
  String role = '';
  int? device;
  StreamSubscription<String>? refresh;
  bool closed = false;
  bool get admin => role == 'ADMINISTRADOR';
  bool get owner => role == 'PROPIETARIO';
  ObraApi({
    http.Client? transport,
    String? url,
    this.onSessionExpired,
    this.testToken,
    this.testUid,
  }) : client = transport ?? http.Client(),
       base = url ?? defaultBase();
  static String defaultBase() {
    const custom = String.fromEnvironment('API_BASE_URL');
    if (custom.isNotEmpty) return custom.replaceFirst(RegExp(r'/$'), '');
    if (kIsWeb) return Uri.base.resolve('/api').toString();
    return 'https://obracontrolservice.onrender.com/api';
  }

  static Future<void>? initialization;
  Future<UserCredential> googleLogin() async {
    if (kIsWeb) {
      return FirebaseAuth.instance.signInWithPopup(GoogleAuthProvider());
    }
    final google = GoogleSignIn.instance;
    await (initialization ??= google.initialize());
    final account = await google.authenticate();
    return FirebaseAuth.instance.signInWithCredential(
      GoogleAuthProvider.credential(idToken: account.authentication.idToken),
    );
  }

  Future<void> login(
    String email,
    String password, {
    bool google = false,
  }) async {
    try {
      uid =
          testUid ??
          (await (google
                  ? googleLogin()
                  : FirebaseAuth.instance.signInWithEmailAndPassword(
                      email: email.trim(),
                      password: password,
                    )))
              .user
              ?.uid;
      final profile = await send('auth/me');
      if (uid == null ||
          uid!.isEmpty ||
          profile['uid'] != uid ||
          ![
            'ADMINISTRADOR',
            'ALMACENERO',
            'PROPIETARIO',
          ].contains(profile['rol'])) {
        throw const ApiError('Perfil sin acceso a ObraControl.');
      }
      role = profile['rol'];
      if (testUid == null &&
          !kIsWeb &&
          defaultTargetPlatform == TargetPlatform.android) {
        unawaited(register());
      }
    } on FirebaseAuthException catch (e) {
      throw ApiError(
        e.code == 'network-request-failed'
            ? 'Revisa tu conexión a internet.'
            : 'Revisa el correo y la contraseña de Firebase.',
      );
    } catch (_) {
      if (testUid == null) await FirebaseAuth.instance.signOut();
      rethrow;
    }
  }

  Future<void> register() async {
    try {
      final fcm = FirebaseMessaging.instance;
      await fcm.requestPermission();
      Future<void> bind(String t) async {
        if (closed) return;
        try {
          final id = (await save('dispositivos', {'token': t}))['id'] as int;
          if (device != null && device != id) {
            await send('dispositivos/$device', method: 'DELETE');
          }
          device = id;
        } catch (_) {
          debugPrint('Registro de avisos pendiente.');
        }
      }

      if (closed) return;
      refresh = fcm.onRegistered.listen(bind);
      await fcm.register();
    } catch (_) {
      debugPrint('FCM no disponible en este dispositivo.');
    }
  }

  Future<dynamic> send(
    String path, {
    String method = 'GET',
    Json? body,
    Uint8List? photo,
    bool binary = false,
  }) async {
    if (uid == null || closed) throw const ApiError('Inicia sesión.');
    try {
      for (final retry in [false, true]) {
        final user = testToken == null
            ? FirebaseAuth.instance.currentUser
            : null;
        if (testToken == null && user?.uid != uid) break;
        final token = await (testToken != null
            ? testToken!(retry)
            : user!.getIdToken(retry));
        if (token == null || closed) break;
        final url = Uri.parse('$base/$path');
        final http.BaseRequest req;
        if (photo != null) {
          final multi = http.MultipartRequest('POST', url);
          multi.fields.addAll(body!.map((k, v) => MapEntry(k, v.toString())));
          final ext = photo.first == 137 ? 'png' : 'jpeg';
          multi.files.add(
            http.MultipartFile.fromBytes(
              'archivo',
              photo,
              filename: 'obra.$ext',
              contentType: http.MediaType('image', ext),
            ),
          );
          req = multi;
        } else {
          final r = http.Request(method, url);
          if (body != null) {
            r.headers['Content-Type'] = 'application/json';
            r.bodyBytes = utf8.encode(jsonEncode(body));
          }
          req = r;
        }
        req.headers['Authorization'] = 'Bearer $token';
        final res = await client
            .send(req)
            .then(http.Response.fromStream)
            .timeout(Duration(seconds: method == 'GET' ? 210 : 45));
        if (res.statusCode == 401) continue;
        if (res.statusCode == 403) {
          throw ApiError(
            path == 'auth/me'
                ? 'Solicita al administrador acceso para este correo.'
                : 'Perfil sin permiso para esta operación.',
          );
        }
        if (res.statusCode >= 300) {
          final raw = utf8.decode(res.bodyBytes, allowMalformed: true);
          throw ApiError(
            (raw.startsWith('{') ? jsonDecode(raw)['detail'] : null) ??
                'Error ${res.statusCode} al procesar la operación.',
          );
        }
        if (binary) return res.bodyBytes;
        return res.bodyBytes.isEmpty
            ? null
            : jsonDecode(utf8.decode(res.bodyBytes));
      }
      uid = null;
      onSessionExpired?.call();
      throw const ApiError('Sesión vencida.');
    } on TimeoutException {
      throw const ApiError('Tiempo de espera agotado.');
    } on http.ClientException {
      throw const ApiError('No se pudo conectar a la API.');
    }
  }

  Future<List<Json>> list(String path) async =>
      (await send(path) as List).cast<Json>();
  Future<Json> save(String path, Json data) async =>
      await send(path, method: 'POST', body: data) as Json;
  Future<void> logout() async {
    await refresh?.cancel();
    if (device != null && uid != null) {
      try {
        await send('dispositivos/$device', method: 'DELETE');
      } catch (_) {}
    }
    if (testUid == null && FirebaseAuth.instance.currentUser?.uid == uid) {
      await FirebaseAuth.instance.signOut();
    }
    close();
  }

  void close() {
    closed = true;
    refresh?.cancel();
    client.close();
  }
}

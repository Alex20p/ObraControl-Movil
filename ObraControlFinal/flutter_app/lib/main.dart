import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';

import 'api.dart';
import 'panel.dart' as movil;
import 'design.dart';
import 'workspace.dart';

import 'package:firebase_core/firebase_core.dart';

import 'firebase_options.dart';

void main() async {
  WidgetsFlutterBinding.ensureInitialized();
  if (!kIsWeb && defaultTargetPlatform == TargetPlatform.android) {
    // The shared Android module uses FirebaseInitProvider and owns this session.
    runApp(const MaterialApp(debugShowCheckedModeBanner:false, home:movil.Panel()));
    return;
  }
  await Firebase.initializeApp(options: DefaultFirebaseOptions.currentPlatform);
  runApp(const ObraControl());
}

class ObraControl extends StatelessWidget {
  const ObraControl({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'ObraControl',
    debugShowCheckedModeBanner: false,
    theme: appTheme(),
    home: const Access(),
  );
}

class Access extends StatefulWidget {
  const Access({super.key});
  @override
  State<Access> createState() => _AccessState();
}

class _AccessState extends State<Access> {
  final user = TextEditingController(), password = TextEditingController();
  ObraApi? api;
  List<Json> obras = [];
  String? error;
  bool busy = false, visible = false;
  @override
  void dispose() {
    api?.close();
    user.dispose();
    password.dispose();
    super.dispose();
  }

  Future<void> enter({bool google = false}) async {
    if (busy) return;
    if (!google && (user.text.trim().isEmpty || password.text.isEmpty)) {
      setState(() => error = 'Ingresa el usuario y la contraseña.');
      return;
    }
    setState(() {
      busy = true;
      error = null;
    });
    late final ObraApi session;
    session = ObraApi(
      onSessionExpired: () {
        if (mounted && identical(api, session)) {
          Navigator.of(context).popUntil((route) => route.isFirst);
          endSession(expired: true);
        }
      },
    );
    try {
      await session.login(user.text.trim(), password.text, google: google);
      final list = await session.list('obras');
      if (!mounted) {
        session.close();
        return;
      }
      password.clear();
      setState(() {
        api = session;
        obras = list;
        visible = false;
      });
    } catch (e) {
      session.close();
      if (mounted) setState(() => error = e.toString());
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  void endSession({bool expired = false}) {
    api?.logout();
    setState(() {
      api = null;
      obras = [];
      error = expired ? 'La sesión venció. Inicia sesión nuevamente.' : null;
    });
  }

  @override
  Widget build(BuildContext context) {
    if (api != null) {
      return Workspace(api: api!, initial: obras, logout: endSession);
    }
    final wide = MediaQuery.sizeOf(context).width >= 780;
    final banner = Container(
      padding: EdgeInsets.all(wide ? 38 : 22),
      decoration: BoxDecoration(
        color: navy,
        borderRadius: BorderRadius.circular(22),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Brand(),
          SizedBox(height: wide ? 66 : 22),
          const Text(
            'Gestión de obras',
            style: TextStyle(
              color: Colors.white,
              fontSize: 36,
              fontWeight: FontWeight.w800,
              letterSpacing: -1.4,
            ),
          ),
          const SizedBox(height: 8),
          const Text(
            'Materiales, avances y presupuesto.',
            style: TextStyle(color: Color(0xffc3ded4), fontSize: 17),
          ),
          if (wide)
            const Padding(
              padding: EdgeInsets.only(top: 24),
              child: SizedBox(
                width: double.infinity,
                height: 154,
                child: CustomPaint(painter: ElevationDraft()),
              ),
            ),
        ],
      ),
    );
    final form = Padding(
      padding: EdgeInsets.all(wide ? 30 : 12),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        mainAxisSize: MainAxisSize.min,
        children: [
          const Text('Iniciar sesión', style: titleStyle),
          const SizedBox(height: 24),
          TextField(
            controller: user,
            enabled: !busy,
            autofillHints: const [AutofillHints.username],
            textInputAction: TextInputAction.next,
            decoration: const InputDecoration(
              labelText: 'Correo electrónico',
              prefixIcon: Icon(Icons.person_outline),
            ),
          ),
          const SizedBox(height: 16),
          TextField(
            controller: password,
            enabled: !busy,
            obscureText: !visible,
            autofillHints: const [AutofillHints.password],
            onSubmitted: (_) => enter(),
            decoration: InputDecoration(
              labelText: 'Contraseña',
              prefixIcon: const Icon(Icons.lock_outline),
              suffixIcon: IconButton(
                tooltip: visible ? 'Ocultar contraseña' : 'Mostrar contraseña',
                onPressed: () => setState(() => visible = !visible),
                icon: Icon(visible ? Icons.visibility_off : Icons.visibility),
              ),
            ),
          ),
          if (error != null)
            Padding(
              padding: const EdgeInsets.only(top: 12),
              child: Text(
                error!,
                style: TextStyle(color: Theme.of(context).colorScheme.error),
              ),
            ),
          const SizedBox(height: 22),
          FilledButton.icon(
            onPressed: busy ? null : enter,
            icon: const Icon(Icons.login),
            label: Text(busy ? 'Conectando…' : 'Ingresar'),
          ),
          if (kIsWeb || defaultTargetPlatform == TargetPlatform.android)
            OutlinedButton(
              onPressed: busy ? null : () => enter(google: true),
              child: const Text('Continuar con Google'),
            ),
        ],
      ),
    );
    return Scaffold(
      body: SafeArea(
        child: Center(
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(20),
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 1000),
              child: Panel(
                wide
                    ? Row(
                        children: [
                          Expanded(flex: 6, child: banner),
                          Expanded(flex: 5, child: form),
                        ],
                      )
                    : Column(
                        children: [
                          SizedBox(width: double.infinity, child: banner),
                          const SizedBox(height: 16),
                          form,
                        ],
                      ),
                padding: const EdgeInsets.all(10),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

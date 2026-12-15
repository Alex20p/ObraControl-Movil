import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:file_picker/file_picker.dart';
import 'package:uuid/uuid.dart';

import 'api.dart';
import 'save_report.dart' if (dart.library.io) 'save_report_io.dart';

String label(String key) => key
    .replaceAllMapped(RegExp('[A-Z]'), (m) => ' ${m[0]!}')
    .replaceFirstMapped(RegExp('^.'), (m) => m[0]!.toUpperCase());
String display(dynamic v) {
  if (v is Map) {
    return v.entries
        .where((e) => e.value != null)
        .map((e) => '${label(e.key)}: ${display(e.value)}')
        .join('\n');
  }
  if (v is List) return v.map(display).join('\n\n');
  if (v is bool) return v ? 'Sí' : 'No';
  return v.toString();
}

class Gestion extends StatefulWidget {
  final ObraApi api;
  final Json? obra;
  const Gestion({super.key, required this.api, this.obra});
  @override
  State<Gestion> createState() => _GestionState();
}

class _GestionState extends State<Gestion> {
  late final catalog = rootBundle
      .loadString('assets/gestion.json')
      .then((v) => jsonDecode(v) as Json);
  String get role => widget.api.admin
      ? 'I'
      : widget.api.owner
      ? 'P'
      : 'A';
  String path(String v) =>
      v.startsWith('/') ? v.substring(1) : 'obras/${widget.obra!['id']}/$v';
  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: Text(widget.obra?['nombre'] ?? 'Gestión')),
    body: FutureBuilder<Json>(
      future: catalog,
      builder: (context, s) {
        if (s.hasError) return Text(s.error.toString());
        if (!s.hasData) return const Center(child: CircularProgressIndicator());
        return ListView(
          padding: const EdgeInsets.all(16),
          children: [
            for (Json m in s.data!['menu'])
              if (m['roles'].contains(role) &&
                  (widget.obra != null || m['path'].startsWith('/')))
                ListTile(
                  title: Text(m['name']),
                  trailing: const Icon(Icons.chevron_right),
                  onTap: () => open(m, s.data!),
                ),
          ],
        );
      },
    ),
  );
  void open(Json m, Json config) {
    Future<List<Json>> load() async {
      final data = await widget.api.send(path(m['path']));
      return data is List ? data.cast<Json>() : [data as Json];
    }

    var result = load();
    Navigator.push(
      context,
      MaterialPageRoute(
        builder: (context) => StatefulBuilder(
          builder: (context, update) {
            void reload() => update(() => result = load());
            Widget actions([Json? row]) => Wrap(
              spacing: 8,
              children: [
                for (Json a in m['actions'])
                  if (a['row'] == (row != null) &&
                      a['roles'].contains(role) &&
                      (widget.obra != null || a['path'].startsWith('/')))
                    OutlinedButton(
                      onPressed: () async {
                        final changed = await form(
                          a,
                          config,
                          row ?? {},
                          context,
                        );
                        if (changed && context.mounted) reload();
                      },
                      child: Text(a['label']),
                    ),
              ],
            );
            return Scaffold(
              appBar: AppBar(
                title: Text(m['name']),
                actions: [
                  IconButton(
                    onPressed: reload,
                    icon: const Icon(Icons.refresh),
                  ),
                ],
              ),
              body: Column(
                children: [
                  actions(),
                  Expanded(
                    child: FutureBuilder<List<Json>>(
                      future: result,
                      builder: (context, s) {
                        if (s.hasError) {
                          return Center(child: Text(s.error.toString()));
                        }
                        if (!s.hasData) {
                          return const Center(
                            child: CircularProgressIndicator(),
                          );
                        }
                        if (s.data!.isEmpty) {
                          return const Center(child: Text('Sin registros'));
                        }
                        return ListView.builder(
                          padding: const EdgeInsets.all(12),
                          itemCount: s.data!.length,
                          itemBuilder: (context, i) {
                            final x = s.data![i];
                            return Card(
                              child: Padding(
                                padding: const EdgeInsets.all(16),
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    SelectableText(display(x)),
                                    if (m['detail'] == true)
                                      TextButton(
                                        child: const Text('Ver detalle'),
                                        onPressed: () async {
                                          try {
                                            final detail = await widget.api.send(
                                              '${path(m['path'])}/${x['id']}',
                                            );
                                            if (context.mounted) {
                                              showDialog(
                                                context: context,
                                                builder: (_) => AlertDialog(
                                                  scrollable: true,
                                                  content: SelectableText(
                                                    display(detail),
                                                  ),
                                                ),
                                              );
                                            }
                                          } catch (e) {
                                            if (context.mounted) {
                                              ScaffoldMessenger.of(
                                                context,
                                              ).showSnackBar(
                                                SnackBar(
                                                  content: Text(e.toString()),
                                                ),
                                              );
                                            }
                                          }
                                        },
                                      ),
                                    actions(x),
                                  ],
                                ),
                              ),
                            );
                          },
                        );
                      },
                    ),
                  ),
                ],
              ),
            );
          },
        ),
      ),
    );
  }

  Future<bool> form(Json a, Json config, Json row, BuildContext parent) async {
    final uuid = const Uuid().v4(), verb = a['verb'];
    final values = <String, String>{};
    List<String> options(String k) => ((config['options'][k] ?? []) as List)
        .cast<String>()
        .where((v) => k != 'informe' || !config['restricted'][role].contains(v))
        .toList();
    for (String field in a['fields']) {
      final k = field.replaceAll('?', '');
      values[k] =
          (verb == 'PUT' ? row[k] : null)?.toString() ??
          options(k).firstOrNull ??
          '';
    }
    bool busy = false;
    String error = '';
    return await showDialog<bool>(
          context: parent,
          barrierDismissible: false,
          builder: (context) => StatefulBuilder(
            builder: (context, update) {
              Future<void> submit() async {
                if (busy) return;
                update(() {
                  busy = true;
                  error = '';
                });
                try {
                  String url = path(a['path'])
                      .replaceAll('{id}', row['id'].toString())
                      .replaceAll(
                        '{uid}',
                        Uri.encodeComponent(row['uid'].toString()),
                      );
                  final data = <String, dynamic>{};
                  for (String field in a['fields']) {
                    final k = field.replaceAll('?', ''), v = values[k]!.trim();
                    if (v.isEmpty && field.endsWith('?')) continue;
                    if (v.isEmpty) throw ApiError('Completa ${label(k)}');
                    data[k] = config['numbers'].contains(k)
                        ? num.parse(v.replaceAll(',', '.'))
                        : ['activo', 'visible'].contains(k)
                        ? v == 'true'
                        : v;
                  }
                  if (verb == 'FILE' || verb == 'IMAGE') {
                    if (verb == 'FILE') {
                      url +=
                          '/${data.remove('informe')}?${Uri(queryParameters: values.map((k, v) => MapEntry(k, v))..removeWhere((k, v) => !data.containsKey(k))).query}';
                    }
                    final Uint8List bytes = await widget.api.send(
                      url,
                      binary: true,
                    );
                    if (!context.mounted) return;
                    if (verb == 'IMAGE') {
                      await showDialog(
                        context: context,
                        builder: (_) => Dialog(
                          child: InteractiveViewer(child: Image.memory(bytes)),
                        ),
                      );
                    } else {
                      await saveReport(
                        'ObraControl-$uuid.${values['formato']!}',
                        bytes,
                      );
                    }
                  } else if (verb == 'UPLOAD') {
                    final result = await FilePicker.platform.pickFiles(
                      type: FileType.custom,
                      allowedExtensions: ['png', 'jpg', 'jpeg'],
                      withData: true,
                    );
                    if (result == null) return;
                    final bytes = result.files.single.bytes;
                    if (bytes == null || bytes.isEmpty) {
                      throw const ApiError('Imagen vacía');
                    }
                    await widget.api.send(
                      url,
                      method: 'POST',
                      photo: bytes,
                      body: data,
                    );
                  } else {
                    if (a['path'] == 'solicitudes') {
                      data['detalles'] = [
                        {
                          'materialId': data.remove('materialId'),
                          'cantidad': data.remove('cantidad'),
                        },
                      ];
                    }
                    if (a['tipo'] != null) data['tipo'] = a['tipo'];
                    if (data['tipo'] != null || url.endsWith('/atender')) {
                      data['solicitudId'] = uuid;
                    }
                    if (a['path'] == 'avances') data['actividadId'] = row['id'];
                    if (a['path'].startsWith('consultas/') && verb == 'PATCH') {
                      data['estado'] = 'CERRADA';
                    }
                    if (url.endsWith('/activo')) {
                      url += '?activo=${data.remove('activo')}';
                    }
                    await widget.api.send(
                      url,
                      method: verb,
                      body: data.isEmpty ? null : data,
                    );
                  }
                  if (context.mounted) Navigator.pop(context, true);
                } catch (e) {
                  error = e.toString();
                } finally {
                  if (context.mounted) update(() => busy = false);
                }
              }

              return AlertDialog(
                title: Text(a['label']),
                scrollable: true,
                content: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    for (String k in values.keys)
                      Padding(
                        padding: const EdgeInsets.symmetric(vertical: 6),
                        child: options(k).isEmpty
                            ? TextFormField(
                                initialValue: values[k],
                                onChanged: (v) => values[k] = v,
                                decoration: InputDecoration(
                                  labelText:
                                      label(k) +
                                      (a['fields'].contains('$k?')
                                          ? ' (opcional)'
                                          : ''),
                                  hintText:
                                      RegExp('fecha|inicio|fin|desde|hasta')
                                          .hasMatch(k)
                                      ? 'AAAA-MM-DD'
                                      : null,
                                ),
                              )
                            : DropdownButtonFormField<String>(
                                isExpanded: true,
                                initialValue: values[k],
                                decoration: InputDecoration(
                                  labelText: label(k),
                                ),
                                items: [
                                  for (final v in options(k))
                                    DropdownMenuItem(
                                      value: v,
                                      child: Text(
                                        v == 'true'
                                            ? 'Sí'
                                            : v == 'false'
                                            ? 'No'
                                            : v,
                                      ),
                                    ),
                                ],
                                onChanged: (v) => values[k] = v!,
                              ),
                      ),
                    if (error.isNotEmpty)
                      Text(
                        error,
                        style: TextStyle(
                          color: Theme.of(context).colorScheme.error,
                        ),
                      ),
                  ],
                ),
                actions: [
                  TextButton(
                    onPressed: busy ? null : () => Navigator.pop(context),
                    child: const Text('Cancelar'),
                  ),
                  FilledButton(
                    onPressed: busy ? null : submit,
                    child: Text(busy ? 'Procesando…' : 'Confirmar'),
                  ),
                ],
              );
            },
          ),
        ) ??
        false;
  }
}

import 'dart:typed_data';

import 'package:file_picker/file_picker.dart';

Future<void> saveReport(String name, Uint8List bytes) async {
  await FilePicker.platform.saveFile(fileName: name, bytes: bytes);
}

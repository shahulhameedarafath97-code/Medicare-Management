import 'dart:io';
import 'package:dio/dio.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:path_provider/path_provider.dart';

class ApiClient {
  static const String defaultBaseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'https://mednexus-backend.onrender.com/api/v1',
  );

  final Dio dio;
  final FlutterSecureStorage storage = const FlutterSecureStorage();
  String _activeBaseUrl = defaultBaseUrl;

  ApiClient()
      : dio = Dio(BaseOptions(
          baseUrl: defaultBaseUrl,
          connectTimeout: const Duration(seconds: 20),
          receiveTimeout: const Duration(seconds: 30),
          headers: {'Content-Type': 'application/json'},
        )) {
    _loadSavedBaseUrl();
    dio.interceptors.add(InterceptorsWrapper(
      onRequest: (options, handler) async {
        options.baseUrl = _activeBaseUrl;
        final token = await storage.read(key: 'access_token');
        if (token != null && token.isNotEmpty) {
          options.headers['Authorization'] = 'Bearer $token';
        }
        return handler.next(options);
      },
      onError: (err, handler) async {
        if (err.response?.statusCode == 401 && err.requestOptions.extra['retried'] != true) {
          final refresh = await storage.read(key: 'refresh_token');
          if (refresh != null && refresh.isNotEmpty) {
            try {
              final res = await Dio(BaseOptions(baseUrl: _activeBaseUrl))
                  .post('/auth/refresh', data: {'refreshToken': refresh});
              final data = res.data['data'];
              await storage.write(key: 'access_token', value: data['accessToken']);
              await storage.write(key: 'refresh_token', value: data['refreshToken']);
              err.requestOptions.extra['retried'] = true;
              err.requestOptions.headers['Authorization'] = 'Bearer ${data['accessToken']}';
              final retry = await dio.fetch(err.requestOptions);
              return handler.resolve(retry);
            } catch (_) {
              await clearSession();
            }
          }
        }
        return handler.next(err);
      },
    ));
  }

  String get currentBaseUrl => _activeBaseUrl;

  Future<void> _loadSavedBaseUrl() async {
    final saved = await storage.read(key: 'custom_api_base_url');
    if (saved != null && saved.trim().isNotEmpty) {
      _activeBaseUrl = saved.trim();
      dio.options.baseUrl = _activeBaseUrl;
    }
  }

  Future<void> setBaseUrl(String url) async {
    final cleaned = url.trim().replaceAll(RegExp(r'/+$'), '');
    _activeBaseUrl = cleaned;
    dio.options.baseUrl = cleaned;
    await storage.write(key: 'custom_api_base_url', value: cleaned);
  }

  Future<void> saveSession(String accessToken, String refreshToken, String globalPatientId) async {
    await storage.write(key: 'access_token', value: accessToken);
    await storage.write(key: 'refresh_token', value: refreshToken);
    await storage.write(key: 'global_patient_id', value: globalPatientId);
  }

  Future<void> clearSession() async {
    final savedUrl = await storage.read(key: 'custom_api_base_url');
    await storage.deleteAll();
    if (savedUrl != null) {
      await storage.write(key: 'custom_api_base_url', value: savedUrl);
    }
  }

  Future<String?> getAccessToken() => storage.read(key: 'access_token');

  Future<File> downloadPdf(String endpoint, String filename) async {
    final dir = await getApplicationDocumentsDirectory();
    final filePath = '${dir.path}/$filename';
    await dio.download(endpoint, filePath);
    return File(filePath);
  }
}

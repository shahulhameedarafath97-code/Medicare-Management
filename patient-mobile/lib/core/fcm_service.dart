import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_messaging/firebase_messaging.dart';
import 'package:flutter/foundation.dart';
import 'api_client.dart';

class FcmService {
  static Future<void> initializeAndSync(ApiClient apiClient) async {
    try {
      await Firebase.initializeApp();
      final messaging = FirebaseMessaging.instance;
      await messaging.requestPermission(alert: true, badge: true, sound: true);
      final fcmToken = await messaging.getToken();
      if (fcmToken != null) {
        await apiClient.dio.put('/auth/fcm-token', data: {'fcmToken': fcmToken});
      }
      messaging.onTokenRefresh.listen((newToken) async {
        try {
          await apiClient.dio.put('/auth/fcm-token', data: {'fcmToken': newToken});
        } catch (_) {}
      });
    } catch (e) {
      debugPrint('FCM initialization skipped (configure google-services.json): $e');
    }
  }
}

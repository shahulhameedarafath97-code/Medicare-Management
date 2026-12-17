import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:provider/provider.dart';
import 'package:mednexus_patient_app/core/api_client.dart';
import 'package:mednexus_patient_app/screens/ai_assistant_screen.dart';

void main() {
  testWidgets('AI Assistant screen displays medical safety disclaimer', (WidgetTester tester) async {
    await tester.pumpWidget(
      Provider<ApiClient>(
        create: (_) => ApiClient(),
        child: const MaterialApp(home: AiAssistantScreen()),
      ),
    );
    expect(find.textContaining('not a doctor'), findsOneWidget);
  });
}

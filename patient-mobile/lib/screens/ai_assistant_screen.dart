import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../core/api_client.dart';

class AiAssistantScreen extends StatefulWidget {
  const AiAssistantScreen({super.key});

  @override
  State<AiAssistantScreen> createState() => _AiAssistantScreenState();
}

class _AiAssistantScreenState extends State<AiAssistantScreen> {
  final _ctrl = TextEditingController();
  bool _loading = false;
  Map<String, dynamic>? _reply;

  Future<void> _ask() async {
    if (_ctrl.text.trim().isEmpty) return;
    setState(() => _loading = true);
    try {
      final res = await context.read<ApiClient>().dio.post('/ai/patient', data: {'prompt': _ctrl.text.trim()});
      if (mounted) {
        setState(() {
          _reply = res.data['data'];
          _ctrl.clear();
        });
      }
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final isEmergency = _reply?['emergencyAlert'] == true;
    return Scaffold(
      appBar: AppBar(title: const Text('AI Health Assistant')),
      body: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Container(
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(color: const Color(0xFFE0F2FE), borderRadius: BorderRadius.circular(12)),
              child: const Text(
                'Informational only: This AI assistant is not a doctor, cannot diagnose, and cannot prescribe medicine. For emergencies, call 112/911 immediately.',
                style: TextStyle(fontSize: 12),
              ),
            ),
            const SizedBox(height: 12),
            Row(
              children: [
                Expanded(
                  child: TextField(
                    controller: _ctrl,
                    decoration: const InputDecoration(hintText: 'Ask about reports, medicines, or departments...', border: OutlineInputBorder()),
                  ),
                ),
                const SizedBox(width: 8),
                FilledButton(onPressed: _loading ? null : _ask, child: const Text('Ask')),
              ],
            ),
            const SizedBox(height: 16),
            if (_loading) const Center(child: CircularProgressIndicator()),
            if (_reply != null)
              Expanded(
                child: SingleChildScrollView(
                  child: Container(
                    padding: const EdgeInsets.all(16),
                    decoration: BoxDecoration(
                      color: isEmergency ? Colors.red.shade50 : Colors.white,
                      borderRadius: BorderRadius.circular(16),
                      border: Border.all(color: isEmergency ? Colors.red.shade300 : const Color(0xFFE2E8F0)),
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        if (isEmergency)
                          const Padding(
                            padding: EdgeInsets.only(bottom: 8),
                            child: Text('URGENT EMERGENCY CARE ADVISED', style: TextStyle(color: Colors.red, fontWeight: FontWeight.bold)),
                          ),
                        Text(_reply!['response'] ?? ''),
                        const SizedBox(height: 10),
                        Text(_reply!['disclaimer'] ?? '', style: const TextStyle(fontSize: 11, color: Colors.black54)),
                      ],
                    ),
                  ),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

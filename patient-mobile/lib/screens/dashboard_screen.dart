import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../core/api_client.dart';

class DashboardScreen extends StatefulWidget {
  final VoidCallback onSignedOut;
  const DashboardScreen({super.key, required this.onSignedOut});

  @override
  State<DashboardScreen> createState() => _DashboardScreenState();
}

class _DashboardScreenState extends State<DashboardScreen> {
  Map<String, dynamic>? _profile;
  List<dynamic> _tokens = [];
  List<dynamic> _notifications = [];
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() => _loading = true);
    final dio = context.read<ApiClient>().dio;
    try {
      final results = await Future.wait([
        dio.get('/patient/profile'),
        dio.get('/patient/tokens'),
        dio.get('/notifications'),
      ]);
      if (mounted) {
        setState(() {
          _profile = results[0].data['data'];
          _tokens = results[1].data['data'] ?? [];
          _notifications = results[2].data['data'] ?? [];
          _loading = false;
        });
      }
    } catch (_) {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _signOut() async {
    final client = context.read<ApiClient>();
    await client.clearSession();
    widget.onSignedOut();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('MedNexus Health'),
        actions: [
          IconButton(onPressed: _load, icon: const Icon(Icons.refresh)),
          IconButton(onPressed: _signOut, icon: const Icon(Icons.logout)),
        ],
      ),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.all(16),
                children: [
                  if (_profile != null)
                    Container(
                      padding: const EdgeInsets.all(20),
                      decoration: BoxDecoration(
                        gradient: const LinearGradient(colors: [Color(0xFF0284C7), Color(0xFF0D9488)]),
                        borderRadius: BorderRadius.circular(20),
                      ),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            _profile!['globalPatientId'] ?? 'PAT-ID',
                            style: const TextStyle(color: Colors.white70, fontWeight: FontWeight.bold, fontSize: 13),
                          ),
                          const SizedBox(height: 4),
                          Text(
                            _profile!['fullName'] ?? '',
                            style: const TextStyle(color: Colors.white, fontWeight: FontWeight.bold, fontSize: 20),
                          ),
                          const SizedBox(height: 6),
                          Text(
                            'Blood: ${_profile!['bloodGroup'] ?? '-'} · Allergies: ${_profile!['allergies'] ?? 'None listed'}',
                            style: const TextStyle(color: Colors.white, fontSize: 12),
                          ),
                        ],
                      ),
                    ),
                  const SizedBox(height: 20),
                  const Text('My Active Tokens & Queue Position', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
                  const SizedBox(height: 8),
                  if (_tokens.isEmpty)
                    const Card(child: Padding(padding: EdgeInsets.all(16), child: Text('No active tokens yet. Search a hospital to book.')))
                  else
                    ..._tokens.map((item) {
                      final t = item['token'];
                      return Card(
                        margin: const EdgeInsets.only(bottom: 10),
                        child: ListTile(
                          leading: CircleAvatar(
                            backgroundColor: const Color(0xFFE0F2FE),
                            child: Text('#${t['tokenNumber']}', style: const TextStyle(fontWeight: FontWeight.bold, color: Color(0xFF0284C7))),
                          ),
                          title: Text('${item['hospitalName']} · ${item['targetName']}'),
                          subtitle: Text('${t['appointmentDate']} · Queue Position: ${t['queuePosition'] == 0 ? '-' : '#${t['queuePosition']}'}'),
                          trailing: Chip(label: Text(t['status'], style: const TextStyle(fontSize: 11))),
                        ),
                      );
                    }),
                  const SizedBox(height: 16),
                  const Text('Recent Notifications', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
                  const SizedBox(height: 8),
                  ..._notifications.take(10).map((n) => Card(
                        margin: const EdgeInsets.only(bottom: 8),
                        child: ListTile(
                          leading: const Icon(Icons.notifications_active_outlined, color: Color(0xFF0D9488)),
                          title: Text(n['title'] ?? '', style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 13)),
                          subtitle: Text(n['message'] ?? '', style: const TextStyle(fontSize: 12)),
                        ),
                      )),
                ],
              ),
            ),
    );
  }
}

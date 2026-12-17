import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:provider/provider.dart';
import '../core/api_client.dart';

class HospitalsScreen extends StatefulWidget {
  const HospitalsScreen({super.key});

  @override
  State<HospitalsScreen> createState() => _HospitalsScreenState();
}

class _HospitalsScreenState extends State<HospitalsScreen> {
  final _searchCtrl = TextEditingController();
  List<dynamic> _hospitals = [];
  Map<String, dynamic>? _details;
  Map<String, dynamic>? _availability;
  String? _selectedHospitalId;
  String? _selectedTargetType;
  String? _selectedTargetId;
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _searchHospitals();
  }

  Future<void> _searchHospitals() async {
    setState(() => _loading = true);
    try {
      final res = await context.read<ApiClient>().dio.get('/public/hospitals', queryParameters: {
        if (_searchCtrl.text.trim().isNotEmpty) 'query': _searchCtrl.text.trim(),
      });
      if (mounted) setState(() => _hospitals = res.data['data'] ?? []);
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _openHospital(String hospitalId) async {
    final res = await context.read<ApiClient>().dio.get('/public/hospitals/$hospitalId');
    if (mounted) {
      setState(() {
        _selectedHospitalId = hospitalId;
        _details = res.data['data'];
        _availability = null;
      });
    }
  }

  Future<void> _checkAvailability(String targetType, String targetId) async {
    final today = DateFormat('yyyy-MM-dd').format(DateTime.now());
    final res = await context.read<ApiClient>().dio.get('/public/tokens/availability', queryParameters: {
      'hospitalId': _selectedHospitalId,
      'targetType': targetType,
      'targetId': targetId,
      'date': today,
    });
    if (mounted) {
      setState(() {
        _selectedTargetType = targetType;
        _selectedTargetId = targetId;
        _availability = res.data['data'];
      });
    }
  }

  Future<void> _bookToken() async {
    if (_selectedHospitalId == null || _selectedTargetType == null || _selectedTargetId == null) return;
    final today = DateFormat('yyyy-MM-dd').format(DateTime.now());
    try {
      final res = await context.read<ApiClient>().dio.post('/tokens/book', data: {
        'hospitalId': _selectedHospitalId,
        'targetType': _selectedTargetType,
        'targetId': _selectedTargetId,
        'appointmentDate': today,
        'bookingChannel': 'MOBILE_APP',
      });
      final tokenNum = res.data['data']['token']['tokenNumber'];
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('Token #$tokenNum booked successfully!')),
        );
      }
      await _checkAvailability(_selectedTargetType!, _selectedTargetId!);
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Could not book token (limit reached or duplicate active booking).')),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Find Hospitals & Book Token')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Row(
            children: [
              Expanded(
                child: TextField(
                  controller: _searchCtrl,
                  decoration: const InputDecoration(
                    hintText: 'Search by hospital name or city...',
                    prefixIcon: Icon(Icons.search),
                    border: OutlineInputBorder(),
                  ),
                ),
              ),
              const SizedBox(width: 8),
              FilledButton(onPressed: _searchHospitals, child: const Text('Search')),
            ],
          ),
          const SizedBox(height: 16),
          if (_loading)
            const Center(child: CircularProgressIndicator())
          else
            ..._hospitals.map((h) => Card(
                  margin: const EdgeInsets.only(bottom: 10),
                  child: ListTile(
                    title: Text(h['name'] ?? '', style: const TextStyle(fontWeight: FontWeight.bold)),
                    subtitle: Text('${h['city']}, ${h['state']} · ${h['hospitalType']}'),
                    trailing: const Icon(Icons.chevron_right),
                    onTap: () => _openHospital(h['id']),
                  ),
                )),
          if (_details != null) ...[
            const Divider(height: 28),
            Text('Doctors at ${_details!['hospital']['name']}', style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
            const SizedBox(height: 8),
            ...(_details!['doctors'] as List).map((d) => Card(
                  margin: const EdgeInsets.only(bottom: 8),
                  child: ListTile(
                    title: Text('Dr. ${d['fullName']}'),
                    subtitle: Text('${d['specialization']} · Fee ₹${d['consultationFee']}'),
                    trailing: TextButton(
                      onPressed: () => _checkAvailability('DOCTOR_CONSULTATION', d['id']),
                      child: const Text('Tokens'),
                    ),
                  ),
                )),
            const SizedBox(height: 10),
            Text('Lab & Scan Facilities', style: const TextStyle(fontWeight: FontWeight.bold, fontSize: 15)),
            ...(_details!['facilities'] as List).map((f) => Card(
                  margin: const EdgeInsets.only(top: 8),
                  child: ListTile(
                    title: Text(f['name']),
                    subtitle: Text('${f['facilityType']} · Fee ₹${f['fee']}'),
                    trailing: TextButton(
                      onPressed: () => _checkAvailability(f['facilityType'], f['id']),
                      child: const Text('Book'),
                    ),
                  ),
                )),
          ],
          if (_availability != null) ...[
            const SizedBox(height: 16),
            Container(
              padding: const EdgeInsets.all(16),
              decoration: BoxDecoration(
                color: const Color(0xFFF0FDFA),
                borderRadius: BorderRadius.circular(16),
                border: Border.all(color: const Color(0xFF99F6E4)),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text('${_availability!['targetName']}', style: const TextStyle(fontWeight: FontWeight.bold)),
                  const SizedBox(height: 4),
                  Text('Booked: ${_availability!['bookedCount']} · Remaining: ${_availability!['remainingCount']} · Next Token: #${_availability!['nextTokenNumber']}'),
                  const SizedBox(height: 10),
                  FilledButton(
                    onPressed: (_availability!['remainingCount'] ?? 0) > 0 ? _bookToken : null,
                    child: Text('Confirm Token #${_availability!['nextTokenNumber']}'),
                  ),
                ],
              ),
            ),
          ],
        ],
      ),
    );
  }
}

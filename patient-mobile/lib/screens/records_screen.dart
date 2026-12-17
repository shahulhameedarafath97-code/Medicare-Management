import 'package:flutter/material.dart';
import 'package:open_filex/open_filex.dart';
import 'package:provider/provider.dart';
import '../core/api_client.dart';

class RecordsScreen extends StatefulWidget {
  const RecordsScreen({super.key});

  @override
  State<RecordsScreen> createState() => _RecordsScreenState();
}

class _RecordsScreenState extends State<RecordsScreen> {
  Map<String, dynamic>? _records;
  List<dynamic> _consents = [];
  List<dynamic> _hospitals = [];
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
      final res = await Future.wait([
        dio.get('/patient/records'),
        dio.get('/patient/consents'),
        dio.get('/public/hospitals'),
      ]);
      if (mounted) {
        setState(() {
          _records = res[0].data['data'];
          _consents = res[1].data['data'] ?? [];
          _hospitals = res[2].data['data'] ?? [];
          _loading = false;
        });
      }
    } catch (_) {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _downloadAndOpen(String endpoint, String filename) async {
    final file = await context.read<ApiClient>().downloadPdf(endpoint, filename);
    await OpenFilex.open(file.path);
  }

  Future<void> _grantConsent(String hospitalId) async {
    await context.read<ApiClient>().dio.post('/patient/consents', data: {
      'targetHospitalId': hospitalId,
      'shareMedicalHistory': true,
      'sharePrescriptions': true,
      'shareLabReports': true,
      'shareScanReports': true,
    });
    await _load();
  }

  Future<void> _revokeConsent(String consentId) async {
    await context.read<ApiClient>().dio.post('/patient/consents/$consentId/revoke');
    await _load();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Medical Records & Privacy')),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : RefreshIndicator(
              onRefresh: _load,
              child: ListView(
                padding: const EdgeInsets.all(16),
                children: [
                  const Text('My Prescriptions', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
                  const SizedBox(height: 8),
                  ...(_records?['prescriptions'] as List? ?? []).map((rx) => Card(
                        margin: const EdgeInsets.only(bottom: 8),
                        child: ListTile(
                          title: Text('${rx['prescriptionCode']} — ${rx['diagnosis']}'),
                          subtitle: Text('Date: ${rx['prescribedDate']}'),
                          trailing: IconButton(
                            icon: const Icon(Icons.picture_as_pdf, color: Color(0xFF0284C7)),
                            onPressed: () => _downloadAndOpen('/prescriptions/${rx['id']}/pdf', '${rx['prescriptionCode']}.pdf'),
                          ),
                        ),
                      )),
                  const SizedBox(height: 16),
                  const Text('My Verified Lab Reports', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
                  const SizedBox(height: 8),
                  ...(_records?['labReports'] as List? ?? []).map((r) => Card(
                        margin: const EdgeInsets.only(bottom: 8),
                        child: ListTile(
                          title: Text('${r['reportCode']} — ${r['testName']}'),
                          trailing: IconButton(
                            icon: const Icon(Icons.picture_as_pdf, color: Color(0xFF0D9488)),
                            onPressed: () => _downloadAndOpen('/lab/reports/${r['id']}/pdf', '${r['reportCode']}.pdf'),
                          ),
                        ),
                      )),
                  const SizedBox(height: 16),
                  const Text('My Scan Reports', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
                  const SizedBox(height: 8),
                  ...(_records?['scanReports'] as List? ?? []).map((s) => Card(
                        margin: const EdgeInsets.only(bottom: 8),
                        child: ListTile(
                          title: Text('${s['reportCode']} — ${s['impression']}'),
                          trailing: IconButton(
                            icon: const Icon(Icons.picture_as_pdf, color: Color(0xFF0284C7)),
                            onPressed: () => _downloadAndOpen('/scan/reports/${s['id']}/pdf', '${s['reportCode']}.pdf'),
                          ),
                        ),
                      )),
                  const Divider(height: 28),
                  const Text('Cross-Hospital Sharing Consent', style: TextStyle(fontWeight: FontWeight.bold, fontSize: 16)),
                  const Text('Records are isolated per hospital unless you grant access below.', style: TextStyle(fontSize: 12, color: Colors.black54)),
                  const SizedBox(height: 8),
                  Wrap(
                    spacing: 8,
                    children: _hospitals
                        .map<Widget>((h) => ActionChip(
                              label: Text('Share with ${h['name']}'),
                              onPressed: () => _grantConsent(h['id']),
                            ))
                        .toList(),
                  ),
                  const SizedBox(height: 10),
                  ..._consents.map((c) {
                    final consent = c['consent'];
                    return Card(
                      child: ListTile(
                        title: Text(c['targetHospitalName'] ?? 'Hospital'),
                        subtitle: Text('Status: ${consent['status']}'),
                        trailing: consent['status'] == 'GRANTED'
                            ? TextButton(onPressed: () => _revokeConsent(consent['id']), child: const Text('Revoke', style: TextStyle(color: Colors.red)))
                            : null,
                      ),
                    );
                  }),
                ],
              ),
            ),
    );
  }
}

import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import '../core/api_client.dart';
import '../core/fcm_service.dart';

class AuthScreen extends StatefulWidget {
  final VoidCallback onAuthenticated;
  const AuthScreen({super.key, required this.onAuthenticated});

  @override
  State<AuthScreen> createState() => _AuthScreenState();
}

class _AuthScreenState extends State<AuthScreen> {
  bool _isRegister = false;
  bool _loading = false;
  String? _error;

  final _emailCtrl = TextEditingController();
  final _passwordCtrl = TextEditingController();
  final _nameCtrl = TextEditingController();
  final _mobileCtrl = TextEditingController();
  final _dobCtrl = TextEditingController(text: '1994-05-10');
  final _emergencyCtrl = TextEditingController();
  String _gender = 'MALE';

  Future<void> _submit() async {
    setState(() {
      _loading = true;
      _error = null;
    });

    final client = context.read<ApiClient>();
    try {
      final res = _isRegister
          ? await client.dio.post('/auth/patient/register', data: {
              'fullName': _nameCtrl.text.trim(),
              'email': _emailCtrl.text.trim(),
              'mobileNumber': _mobileCtrl.text.trim(),
              'dateOfBirth': _dobCtrl.text.trim(),
              'gender': _gender,
              'emergencyContact': _emergencyCtrl.text.trim(),
              'password': _passwordCtrl.text,
            })
          : await client.dio.post('/auth/login', data: {
              'email': _emailCtrl.text.trim(),
              'password': _passwordCtrl.text,
            });

      final data = res.data['data'];
      final user = data['user'];
      final roles = List<String>.from(user['roles'] ?? []);
      if (!roles.contains('PATIENT')) {
        setState(() => _error = 'Please sign in using a Patient account.');
        return;
      }

      await client.saveSession(
        data['accessToken'],
        data['refreshToken'],
        user['globalPatientId'] ?? '',
      );
      await FcmService.initializeAndSync(client);
      widget.onAuthenticated();
    } catch (e) {
      setState(() => _error = 'Authentication failed. Check credentials or duplicate profile rules.');
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _openServerSettings() async {
    final client = context.read<ApiClient>();
    final ctrl = TextEditingController(text: client.currentBaseUrl);
    await showDialog<void>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Backend API URL'),
        content: TextField(
          controller: ctrl,
          decoration: const InputDecoration(
            labelText: 'Server API Base URL',
            hintText: 'https://mednexus-backend.onrender.com/api/v1',
          ),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx), child: const Text('Cancel')),
          FilledButton(
            onPressed: () async {
              if (ctrl.text.trim().isNotEmpty) {
                await client.setBaseUrl(ctrl.text.trim());
              }
              if (ctx.mounted) Navigator.pop(ctx);
            },
            child: const Text('Save'),
          ),
        ],
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        backgroundColor: Colors.transparent,
        elevation: 0,
        actions: [
          IconButton(
            tooltip: 'Configure Backend URL',
            onPressed: _openServerSettings,
            icon: const Icon(Icons.settings_outlined),
          ),
        ],
      ),
      body: SafeArea(
        child: SingleChildScrollView(
          padding: const EdgeInsets.all(24),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              const SizedBox(height: 24),
              const Icon(Icons.health_and_safety, size: 56, color: Color(0xFF0284C7)),
              const SizedBox(height: 12),
              Text(
                'MedNexus Patient',
                textAlign: TextAlign.center,
                style: Theme.of(context).textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.bold),
              ),
              const SizedBox(height: 4),
              const Text(
                'One Global Patient ID across all hospitals',
                textAlign: TextAlign.center,
                style: TextStyle(color: Colors.black54, fontSize: 13),
              ),
              const SizedBox(height: 24),
              SegmentedButton<bool>(
                segments: const [
                  ButtonSegment(value: false, label: Text('Sign In')),
                  ButtonSegment(value: true, label: Text('Register')),
                ],
                selected: {_isRegister},
                onSelectionChanged: (s) => setState(() => _isRegister = s.first),
              ),
              const SizedBox(height: 16),
              if (_error != null)
                Container(
                  padding: const EdgeInsets.all(12),
                  margin: const EdgeInsets.only(bottom: 12),
                  decoration: BoxDecoration(
                    color: Colors.red.shade50,
                    borderRadius: BorderRadius.circular(12),
                  ),
                  child: Text(_error!, style: TextStyle(color: Colors.red.shade800, fontSize: 12)),
                ),
              if (_isRegister) ...[
                TextField(controller: _nameCtrl, decoration: const InputDecoration(labelText: 'Full Name', border: OutlineInputBorder())),
                const SizedBox(height: 12),
                TextField(controller: _mobileCtrl, decoration: const InputDecoration(labelText: 'Mobile Number', border: OutlineInputBorder())),
                const SizedBox(height: 12),
                TextField(controller: _dobCtrl, decoration: const InputDecoration(labelText: 'Date of Birth (YYYY-MM-DD)', border: OutlineInputBorder())),
                const SizedBox(height: 12),
                DropdownButtonFormField<String>(
                  value: _gender,
                  decoration: const InputDecoration(labelText: 'Gender', border: OutlineInputBorder()),
                  items: const [
                    DropdownMenuItem(value: 'MALE', child: Text('Male')),
                    DropdownMenuItem(value: 'FEMALE', child: Text('Female')),
                    DropdownMenuItem(value: 'OTHER', child: Text('Other')),
                  ],
                  onChanged: (v) => setState(() => _gender = v ?? 'MALE'),
                ),
                const SizedBox(height: 12),
                TextField(controller: _emergencyCtrl, decoration: const InputDecoration(labelText: 'Emergency Contact', border: OutlineInputBorder())),
                const SizedBox(height: 12),
              ],
              TextField(controller: _emailCtrl, decoration: const InputDecoration(labelText: 'Email Address', border: OutlineInputBorder())),
              const SizedBox(height: 12),
              TextField(controller: _passwordCtrl, obscureText: true, decoration: const InputDecoration(labelText: 'Password', border: OutlineInputBorder())),
              const SizedBox(height: 20),
              FilledButton(
                onPressed: _loading ? null : _submit,
                style: FilledButton.styleFrom(padding: const EdgeInsets.symmetric(vertical: 14)),
                child: _loading
                    ? const SizedBox(height: 20, width: 20, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
                    : Text(_isRegister ? 'Create Global Patient ID' : 'Sign In'),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

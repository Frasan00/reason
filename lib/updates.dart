import 'dart:async';

import 'package:material_ui/material_ui.dart';

import 'l10n/errors.dart';
import 'l10n/generated/app_localizations.dart';
import 'recorder_controller.dart';
import 'settings.dart';

const _dayMs = 24 * 60 * 60 * 1000;

/// GitHub is asked at most once a day unless the user asks by hand.
bool updateCheckDue(int lastCheckMs) =>
    DateTime.now().millisecondsSinceEpoch - lastCheckMs >= _dayMs;

/// Looks for a release and, when there is one, offers to install it.
Future<void> checkForUpdates(
  BuildContext context, {
  required RecorderController recorder,
  required SettingsController settings,
  required bool manual,
}) async {
  final l10n = AppLocalizations.of(context);
  final current = settings.settings;
  if (!manual &&
      (!current.checkUpdates || !updateCheckDue(current.lastUpdateCheckMs))) {
    return;
  }
  try {
    final info = await recorder.checkForUpdate();
    await settings.update(
      current.copyWith(
        lastUpdateCheckMs: DateTime.now().millisecondsSinceEpoch,
      ),
    );
    if (!context.mounted) return;
    if (info == null) {
      if (manual) _snack(context, l10n.upToDate);
      return;
    }
    await _offer(
      context,
      recorder,
      info,
      autoDownload: current.autoDownloadUpdates,
    );
  } on RecorderException catch (error) {
    if (manual && context.mounted) _snack(context, error.text(l10n));
  }
}

Future<void> _offer(
  BuildContext context,
  RecorderController recorder,
  UpdateInfo info, {
  required bool autoDownload,
}) async {
  final l10n = AppLocalizations.of(context);
  String? path;
  if (autoDownload) {
    _snack(context, l10n.updateDownloading(info.versionName));
    path = await _download(context, recorder, info);
    if (path == null || !context.mounted) return;
  }
  final install = await showDialog<bool>(
    context: context,
    builder: (context) => AlertDialog(
      title: Text(
        path == null
            ? l10n.updateAvailable(info.versionName)
            : l10n.updateReady(info.versionName),
      ),
      content: path == null ? Text(l10n.autoDownloadDetail) : null,
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context, false),
          child: Text(l10n.notNow),
        ),
        FilledButton(
          onPressed: () => Navigator.pop(context, true),
          child: Text(
            path == null ? l10n.updateDownloadAndInstall : l10n.updateInstall,
          ),
        ),
      ],
    ),
  );
  if (install != true || !context.mounted) return;
  path ??= await _download(context, recorder, info);
  if (path == null || !context.mounted) return;
  try {
    await recorder.installUpdate(path);
  } on RecorderException catch (error) {
    if (context.mounted) _snack(context, error.text(l10n));
  }
}

Future<String?> _download(
  BuildContext context,
  RecorderController recorder,
  UpdateInfo info,
) async {
  final l10n = AppLocalizations.of(context);
  final progress = ValueNotifier<double?>(null);
  final subscription = recorder.updateProgress.listen(
    (value) => progress.value = value.fraction,
    onError: (Object _) {},
  );
  unawaited(
    showDialog<void>(
      context: context,
      barrierDismissible: false,
      builder: (context) =>
          _DownloadingDialog(version: info.versionName, progress: progress),
    ),
  );
  try {
    final path = await recorder.downloadUpdate(info);
    if (path.isEmpty) {
      if (context.mounted) _snack(context, l10n.updateFailed);
      return null;
    }
    return path;
  } on RecorderException catch (error) {
    if (context.mounted) _snack(context, error.text(l10n));
    return null;
  } finally {
    await subscription.cancel();
    if (context.mounted) {
      Navigator.of(context, rootNavigator: true).pop();
    }
    WidgetsBinding.instance.addPostFrameCallback((_) => progress.dispose());
  }
}

/// Shown while the APK is fetched, so the download is never invisible.
class _DownloadingDialog extends StatelessWidget {
  const _DownloadingDialog({required this.version, required this.progress});

  final String version;
  final ValueNotifier<double?> progress;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return PopScope(
      canPop: false,
      child: AlertDialog(
        title: Text(l10n.updateDownloading(version)),
        content: ValueListenableBuilder<double?>(
          valueListenable: progress,
          builder: (context, fraction, _) => Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              LinearProgressIndicator(value: fraction, minHeight: 6),
              const SizedBox(height: 12),
              Text(
                fraction == null
                    ? l10n.checking
                    : '${(fraction * 100).round()}%',
                style: Theme.of(context).textTheme.bodySmall,
              ),
            ],
          ),
        ),
      ),
    );
  }
}

void _snack(BuildContext context, String message) {
  if (!context.mounted) return;
  ScaffoldMessenger.of(context).showSnackBar(
    SnackBar(content: Text(message), duration: const Duration(seconds: 6)),
  );
}

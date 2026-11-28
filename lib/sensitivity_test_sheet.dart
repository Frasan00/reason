import 'dart:async';

import 'package:material_ui/material_ui.dart';

import 'l10n/generated/app_localizations.dart';
import 'recorder_controller.dart';
import 'settings.dart';

/// Lets the user shake the phone and see where the crash threshold sits.
class SensitivityTestSheet extends StatefulWidget {
  const SensitivityTestSheet({
    super.key,
    required this.sensitivity,
    required this.samples,
    required this.onStart,
    required this.onStop,
  });

  final CrashSensitivity sensitivity;
  final Stream<JoltSample> samples;
  final Future<void> Function() onStart;
  final Future<void> Function() onStop;

  @override
  State<SensitivityTestSheet> createState() => _SensitivityTestSheetState();
}

class _SensitivityTestSheetState extends State<SensitivityTestSheet> {
  @override
  void initState() {
    super.initState();
    unawaited(widget.onStart());
  }

  @override
  void dispose() {
    unawaited(widget.onStop());
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final l10n = AppLocalizations.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(24, 8, 24, 24),
      child: StreamBuilder<JoltSample>(
        stream: widget.samples,
        builder: (context, snapshot) {
          final sample =
              snapshot.data ??
              const JoltSample(
                joltMps2: 0,
                thresholdMps2: 0,
                counted: false,
                hits: 0,
              );
          final threshold = sample.thresholdG > 0 ? sample.thresholdG : 1.5;
          return Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(l10n.testSensitivity, style: theme.textTheme.titleLarge),
              const SizedBox(height: 8),
              Text(
                l10n.testSensitivityBody,
                style: theme.textTheme.bodyMedium?.copyWith(
                  color: theme.colorScheme.onSurfaceVariant,
                ),
              ),
              const SizedBox(height: 24),
              Row(
                crossAxisAlignment: CrossAxisAlignment.baseline,
                textBaseline: TextBaseline.alphabetic,
                children: [
                  Text(
                    sample.joltG.toStringAsFixed(1),
                    style: theme.textTheme.displaySmall?.copyWith(
                      fontFeatures: const [FontFeature.tabularFigures()],
                      color: sample.counted
                          ? const Color(0xFFE5484D)
                          : Colors.white,
                    ),
                  ),
                  const SizedBox(width: 6),
                  Text('g', style: theme.textTheme.titleMedium),
                  const Spacer(),
                  Text(
                    l10n.testHits(sample.hits),
                    style: theme.textTheme.bodySmall?.copyWith(
                      color: theme.colorScheme.onSurfaceVariant,
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 12),
              _Meter(
                joltG: sample.joltG,
                thresholdG: threshold,
                counted: sample.counted,
              ),
              const SizedBox(height: 8),
              Text(
                l10n.testThreshold(threshold.toStringAsFixed(1)),
                style: theme.textTheme.bodySmall?.copyWith(
                  color: theme.colorScheme.onSurfaceVariant,
                ),
              ),
              const SizedBox(height: 16),
              Text(
                l10n.testOncePerMinute,
                style: theme.textTheme.bodySmall?.copyWith(
                  color: theme.colorScheme.onSurfaceVariant,
                ),
              ),
              const SizedBox(height: 24),
              Align(
                alignment: Alignment.centerRight,
                child: FilledButton(
                  onPressed: () => Navigator.pop(context),
                  child: Text(l10n.close),
                ),
              ),
            ],
          );
        },
      ),
    );
  }
}

class _Meter extends StatelessWidget {
  const _Meter({
    required this.joltG,
    required this.thresholdG,
    required this.counted,
  });

  final double joltG;
  final double thresholdG;
  final bool counted;

  @override
  Widget build(BuildContext context) {
    final scale = thresholdG * 2;
    final value = (joltG / scale).clamp(0.0, 1.0);
    final line = (thresholdG / scale).clamp(0.0, 1.0);
    return LayoutBuilder(
      builder: (context, constraints) {
        return SizedBox(
          height: 14,
          child: Stack(
            clipBehavior: Clip.none,
            children: [
              Container(
                decoration: BoxDecoration(
                  color: const Color(0x1FFFFFFF),
                  borderRadius: BorderRadius.circular(7),
                ),
              ),
              FractionallySizedBox(
                widthFactor: value,
                child: Container(
                  decoration: BoxDecoration(
                    color: counted
                        ? const Color(0xFFE5484D)
                        : const Color(0xFFF2F1ED),
                    borderRadius: BorderRadius.circular(7),
                  ),
                ),
              ),
              Positioned(
                left: constraints.maxWidth * line - 1,
                top: -4,
                child: Container(
                  width: 2,
                  height: 22,
                  color: const Color(0xFFE5484D),
                ),
              ),
            ],
          ),
        );
      },
    );
  }
}

import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:reason/l10n/l10n.dart';
import 'package:reason/recorder_controller.dart';
import 'package:reason/sensitivity_test_sheet.dart';
import 'package:reason/settings.dart';

Widget _app(Widget child) => MaterialApp(
  locale: const Locale('en'),
  localizationsDelegates: appLocalizationDelegates,
  supportedLocales: appSupportedLocales,
  home: Scaffold(body: child),
);

void main() {
  testWidgets('shows the live jolt against the threshold', (tester) async {
    final samples = StreamController<JoltSample>.broadcast();
    var started = false;
    var stopped = false;
    await tester.pumpWidget(
      _app(
        SensitivityTestSheet(
          sensitivity: CrashSensitivity.normal,
          samples: samples.stream,
          onStart: () async => started = true,
          onStop: () async => stopped = true,
        ),
      ),
    );
    expect(started, isTrue);

    samples.add(
      const JoltSample(
        joltMps2: 17.65,
        thresholdMps2: 14.71,
        counted: true,
        hits: 3,
      ),
    );
    await tester.pump();

    expect(find.text('1.8'), findsOneWidget);
    expect(find.text('Counts above 1.5 g'), findsOneWidget);
    expect(find.text('Hits that would protect a clip: 3'), findsOneWidget);
    expect(find.text('Test the sensitivity'), findsOneWidget);

    await tester.pumpWidget(_app(const SizedBox.shrink()));
    expect(stopped, isTrue);
    await samples.close();
  });
}

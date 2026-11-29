# SPDX-License-Identifier: Apache-2.0
import unittest
from unittest.mock import Mock

from scripts.run_android_benchmarks import SETTING, measure_with_display


class BenchmarkDisplayTest(unittest.TestCase):
    def setUp(self):
        self.setting = '2'
        self.plug = 1
        self.locked = False

    def shell(self, *args):
        if args == ('dumpsys', 'power'):
            awake = self.setting != 'null' and bool(int(self.setting) & self.plug)
            return f'  mPlugType={self.plug}\n  mWakefulness=Awake\n  mStayOn={str(awake).lower()}'
        if args == ('dumpsys', 'window', 'policy'):
            value = str(self.locked).lower()
            return f'    KeyguardServiceDelegate\n      showing={value}\n      inputRestricted={value}\n'
        if args == ('input', 'keyevent', 'KEYCODE_WAKEUP'):
            return ''
        if args == ('settings', 'get', 'global', SETTING):
            return self.setting
        if args[:4] == ('settings', 'put', 'global', SETTING):
            self.setting = args[4]
            return ''
        if args == ('settings', 'delete', 'global', SETTING):
            self.setting = 'null'
            return ''
        self.fail(f'Unexpected device command {args}')

    def test_preserves_usb_preference_when_ac_powers_the_display(self):
        measure_with_display(self.shell, lambda: self.assertEqual(self.setting, '3'))
        self.assertEqual(self.setting, '2')

    def test_failed_measurement_restores_an_unset_preference(self):
        self.setting = 'null'
        with self.assertRaisesRegex(RuntimeError, 'measurement failed'):
            measure_with_display(self.shell, Mock(side_effect=RuntimeError('measurement failed')))
        self.assertEqual(self.setting, 'null')

    def test_preserves_a_new_setting_if_the_owner_changes_it(self):
        with self.assertRaisesRegex(RuntimeError, 'original value was 2'):
            measure_with_display(self.shell, lambda: setattr(self, 'setting', '4'))
        self.assertEqual(self.setting, '4')

    def test_locked_or_unplugged_phone_does_not_start_measurement(self):
        for self.locked, self.plug, reason in ((True, 1, 'Unlock'), (False, 0, 'power')):
            with self.subTest(locked=self.locked, plug=self.plug):
                measure = Mock()
                with self.assertRaisesRegex(RuntimeError, reason):
                    measure_with_display(self.shell, measure)
                measure.assert_not_called()
                self.assertEqual(self.setting, '2')

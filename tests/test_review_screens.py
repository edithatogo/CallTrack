# SPDX-License-Identifier: Apache-2.0
import base64
import unittest

from scripts import review_screens as review


class ScreenReviewTest(unittest.TestCase):
    def test_every_current_reference_is_embedded_and_labels_are_escaped(self):
        html = review.render({}, "before <test>")
        images = list((review.ROOT / review.SCENES).glob("*.png"))
        self.assertTrue(images)
        self.assertEqual(html.count("<img "), len(images))
        for image in images:
            self.assertIn(base64.b64encode(image.read_bytes()).decode(), html)
        self.assertNotIn("<test>", html)
        self.assertIn("before &lt;test&gt;", html)
        self.assertNotIn("<script", html)
        self.assertNotIn('src="http', html)

    def test_previous_render_is_distinct_from_a_new_scenario(self):
        name = next(iter(review.TITLES))
        old = (review.ROOT / review.SCENES / name).read_bytes()
        html = review.render({name: old}, "previous")
        self.assertEqual(2, html.count(base64.b64encode(old).decode()))
        self.assertEqual(len(review.TITLES) - 1, html.count("<figcaption>New scenario"))

    def test_rejects_non_png_data(self):
        with self.assertRaises(ValueError):
            review.render({next(iter(review.TITLES)): b"not an image"}, "old")

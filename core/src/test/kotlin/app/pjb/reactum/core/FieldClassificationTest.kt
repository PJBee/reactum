package app.pjb.reactum.core

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

/**
 * Pure-JVM replacement for the emulator-bound `FieldStateTest` behavioral cases:
 * `isHostileInputType` is bit math only, so it belongs in `:core` tests (review M7).
 * Constants here use the raw `android.text.InputType` values via [InputTypeFlags];
 * the drift guard is `mirroredConstantsMatchAndroidTextInputType` in
 * `keyboard/src/androidTest`.
 */
class FieldClassificationTest :
    StringSpec({
        "password inputType is hostile" {
            val password =
                InputTypeFlags.CLASS_TEXT or InputTypeFlags.VARIATION_PASSWORD
            isHostileInputType(password) shouldBe true
        }

        "web-password inputType is hostile" {
            val webPassword =
                InputTypeFlags.CLASS_TEXT or InputTypeFlags.VARIATION_WEB_PASSWORD
            isHostileInputType(webPassword) shouldBe true
        }

        "visible-password inputType is hostile" {
            // Chrome's shown-password state (eye toggle / reveal): secret either way.
            val visiblePassword =
                InputTypeFlags.CLASS_TEXT or InputTypeFlags.VARIATION_VISIBLE_PASSWORD
            isHostileInputType(visiblePassword) shouldBe true
        }

        "number inputType is hostile" {
            isHostileInputType(InputTypeFlags.CLASS_NUMBER) shouldBe true
        }

        "number with password variation is hostile" {
            // TYPE_CLASS_NUMBER | TYPE_NUMBER_VARIATION_PASSWORD (PIN fields).
            val numberPassword = InputTypeFlags.CLASS_NUMBER or 0x10 // 0x10 = TYPE_NUMBER_VARIATION_PASSWORD
            isHostileInputType(numberPassword) shouldBe true
        }

        "phone inputType is hostile" {
            isHostileInputType(InputTypeFlags.CLASS_PHONE) shouldBe true
        }

        "plain text inputType is not hostile" {
            isHostileInputType(InputTypeFlags.CLASS_TEXT) shouldBe false
        }

        "web email inputType is not hostile" {
            // TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS (0xD0 = 208).
            val webEmail = InputTypeFlags.CLASS_TEXT or 0xD0
            isHostileInputType(webEmail) shouldBe false
        }

        "flag-bit noise does not defeat the mask" {
            // Browsers and native views OR TYPE_TEXT_FLAG_* bits into inputType
            // (Chrome adds AUTO_CORRECT / NO_SUGGESTIONS to web inputs);
            // classification must mask class+variation, not exact-match the raw int.
            // 0x8000 = TYPE_TEXT_FLAG_AUTO_CORRECT, 0x80000 = TYPE_TEXT_FLAG_NO_SUGGESTIONS.
            val noisyWebPassword =
                InputTypeFlags.CLASS_TEXT or
                    InputTypeFlags.VARIATION_WEB_PASSWORD or
                    0x8000 or
                    0x80000
            isHostileInputType(noisyWebPassword) shouldBe true
            val noisyText = InputTypeFlags.CLASS_TEXT or 0x8000 or 0x80000
            isHostileInputType(noisyText) shouldBe false
        }

        "unknown inputType 0 is not hostile" {
            // inputType 0 (field didn't report one) is not secret semantics.
            isHostileInputType(0) shouldBe false
        }
    })

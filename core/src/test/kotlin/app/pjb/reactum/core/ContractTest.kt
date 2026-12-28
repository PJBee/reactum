package app.pjb.reactum.core

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ContractTest :
    StringSpec({
        /** Contract decision, not an implementation detail: the default limit is part of
         * the provider/SourceQuery contract and callers may rely on it. */
        "query defaults to limit 200" {
            SourceQuery().limit shouldBe 200
        }

        "ImageMeta defaults smartTags to empty" {
            val meta =
                ImageMeta(
                    refId = "1",
                    sourceId = "fake",
                    name = "n.png",
                    mimeType = "image/png",
                    tags = emptyList(),
                )
            meta.smartTags shouldBe emptySet()
        }

        "mimeAcceptsImages([image/png]) is Accepts" {
            mimeAcceptsImages(listOf("image/png")) shouldBe FieldAcceptance.Accepts
        }

        "mimeAcceptsImages([image/*, text/plain]) is Accepts" {
            mimeAcceptsImages(listOf("image/*", "text/plain")) shouldBe FieldAcceptance.Accepts
        }

        "mimeAcceptsImages([text/plain]) is Rejects" {
            mimeAcceptsImages(listOf("text/plain")) shouldBe FieldAcceptance.Rejects
        }

        "mimeAcceptsImages([]) is Unknown" {
            mimeAcceptsImages(emptyList()) shouldBe FieldAcceptance.Unknown
        }
    })

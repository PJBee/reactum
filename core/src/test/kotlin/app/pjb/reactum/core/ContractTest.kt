package app.pjb.reactum.core

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest

private class FakeImageSource : ImageSource {
    override val sourceId: String = "fake"

    private val metas =
        listOf(
            ImageMeta(
                refId = "1",
                sourceId = sourceId,
                name = "cat.png",
                mimeType = "image/png",
                tags = listOf("pets"),
            ),
        )

    override suspend fun query(q: SourceQuery): List<ImageMeta> = metas

    override suspend fun resolve(refId: String): ImagePayload? =
        metas.firstOrNull { it.refId == refId }?.let { ImagePayload(it.refId, it.mimeType) }
}

class ContractTest :
    StringSpec({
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

        "fake source round-trips meta through query and resolve" {
            val source = FakeImageSource()
            runTest {
                val metas = source.query(SourceQuery())
                metas.size shouldBe 1
                metas.first().name shouldBe "cat.png"
                source.resolve("1") shouldBe ImagePayload("1", "image/png")
                source.resolve("missing") shouldBe null
            }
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

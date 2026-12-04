package io.tedd.cmp.hig.glass.source

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GlassSourceTest {
    private class FakeLayer(override var alpha: Float = 1f) : HideableLayer {
        override var effectSuppressed = false
    }

    private class FakeMember(override val hiddenLayers: List<HideableLayer>) : GlassMember

    private fun source() = GlassSource(Color.Unspecified, null)

    private fun snapshotMember(): Pair<FakeMember, FakeLayer> =
        FakeMember(List(4) { FakeLayer() }) to FakeLayer()

    @Test
    fun 정지_30프레임_에포크_불변() {
        val s = source()
        val start = s.epoch
        repeat(30) { }
        assertEquals(start, s.epoch)
    }

    @Test
    fun 내용_변경_1회_에포크_1_증가() {
        val s = source()
        val start = s.epoch
        s.onRecorded()
        assertEquals(start + 1, s.epoch)
    }

    @Test
    fun 첫_기록_직전에만_빈_기록_선행() {
        val s = source()
        assertTrue(s.consumePrime())
        assertFalse(s.consumePrime())
        assertFalse(s.consumePrime())
    }

    @Test
    fun 소스_밖_움직임은_에포크에_영향_없음() {
        val s = source()
        val outside = FakeLayer()
        val start = s.epoch
        repeat(120) { outside.alpha = it / 120f }
        assertEquals(start, s.epoch)
    }

    @Test
    fun 기록_횟수만큼만_에포크_증가() {
        val s = source()
        val start = s.epoch
        repeat(3) { s.onRecorded() }
        assertEquals(start + 3, s.epoch)
    }

    @Test
    fun 멤버_등록_해제() {
        val s = source()
        val (m, _) = snapshotMember()
        assertFalse(s.isMember(m))
        s.register(m)
        s.register(m)
        assertTrue(s.isMember(m))
        assertEquals(1, s.memberCount)
        s.unregister(m)
        assertFalse(s.isMember(m))
        assertEquals(0, s.memberCount)
    }

    @Test
    fun hideMembers_중에만_숨김층_alpha_0_R_Snapshot_4개() {
        val s = source()
        val (m, content) = snapshotMember()
        s.register(m)
        assertEquals(4, m.hiddenLayers.size)
        var inside = emptyList<Float>()
        var contentInside = -1f
        s.hideMembers {
            inside = m.hiddenLayers.map { it.alpha }
            contentInside = content.alpha
        }
        assertEquals(listOf(0f, 0f, 0f, 0f), inside)
        assertEquals(1f, contentInside)
        assertTrue(m.hiddenLayers.all { it.alpha == 1f })
    }

    @Test
    fun hideMembers_소스를_읽지_않는_멤버는_숨기지_않음() {
        val s = source()
        val reader = FakeMember(List(2) { FakeLayer() })
        val bystander = object : GlassMember {
            override val hiddenLayers: List<HideableLayer> = List(2) { FakeLayer() }
            override fun readsSource(source: GlassSource) = false
        }
        s.register(reader)
        s.register(bystander)
        var readerInside = emptyList<Float>()
        var bystanderInside = emptyList<Float>()
        s.hideMembers {
            readerInside = reader.hiddenLayers.map { it.alpha }
            bystanderInside = bystander.hiddenLayers.map { it.alpha }
        }
        assertEquals(listOf(0f, 0f), readerInside)
        assertEquals(listOf(1f, 1f), bystanderInside)
        assertTrue(bystander.hiddenLayers.all { it.alpha == 1f })
    }

    @Test
    fun hideMembers_R_Shader_5개_예외에도_복원() {
        val s = source()
        val m = FakeMember(List(5) { FakeLayer() })
        s.register(m)
        assertFailsWith<IllegalStateException> {
            s.hideMembers {
                assertTrue(m.hiddenLayers.all { it.alpha == 0f })
                error("제출 실패")
            }
        }
        assertTrue(m.hiddenLayers.all { it.alpha == 1f })
    }

    @Test
    fun hideMembers_숨김_동안만_효과_끔() {
        val s = source()
        val m = FakeMember(List(3) { FakeLayer() })
        s.register(m)
        var inside = false
        s.hideMembers(suppressEffects = true) { inside = m.hiddenLayers.all { (it as FakeLayer).effectSuppressed } }
        assertTrue(inside)
        assertTrue(m.hiddenLayers.none { (it as FakeLayer).effectSuppressed })
    }

    @Test
    fun hideMembers_기본은_효과_유지() {
        val s = source()
        val m = FakeMember(List(2) { FakeLayer() })
        s.register(m)
        var inside = true
        s.hideMembers { inside = m.hiddenLayers.any { (it as FakeLayer).effectSuppressed } }
        assertFalse(inside)
    }

    @Test
    fun hideMembers_중첩은_저장_alpha_를_덮지_않음() {
        val s = source()
        val m = FakeMember(listOf(FakeLayer(0.5f)))
        s.register(m)
        s.hideMembers {
            s.hideMembers(suppressEffects = true) { assertEquals(0f, m.hiddenLayers[0].alpha) }
            assertEquals(0f, m.hiddenLayers[0].alpha)
            assertFalse((m.hiddenLayers[0] as FakeLayer).effectSuppressed)
        }
        assertEquals(0.5f, m.hiddenLayers[0].alpha)
    }

    @Test
    fun hideMembers_복원은_저장한_alpha_값() {
        val s = source()
        val a = FakeMember(listOf(FakeLayer(0.5f), FakeLayer(0.25f)))
        val b = FakeMember(listOf(FakeLayer(0.75f)))
        s.register(a)
        s.register(b)
        s.hideMembers { }
        assertEquals(listOf(0.5f, 0.25f), a.hiddenLayers.map { it.alpha })
        assertEquals(listOf(0.75f), b.hiddenLayers.map { it.alpha })
    }

    @Test
    fun hideMembers_반환값_전달() {
        assertEquals(7, source().hideMembers { 7 })
    }

    @Test
    fun inputKind_판정표() {
        val s = source()
        val (member, _) = snapshotMember()
        val (outsider, _) = snapshotMember()
        s.register(member)
        val modern = PlatformCaps(liveLayerReference = true)
        val legacy = PlatformCaps(liveLayerReference = false)
        assertEquals(InputKind.SnapshotHidden, inputKind(member, s, modern))
        assertEquals(InputKind.SnapshotHidden, inputKind(member, s, legacy))
        assertEquals(InputKind.Live, inputKind(outsider, s, modern))
        assertEquals(InputKind.SnapshotPlain, inputKind(outsider, s, legacy))
        assertEquals(InputKind.Live, inputKind(null, s, modern))
        assertEquals(InputKind.SnapshotPlain, inputKind(null, s, legacy))
    }

    @Test
    fun 멤버와_비멤버가_함께_읽으면_스냅샷_키가_둘() {
        val s = source()
        val (member, _) = snapshotMember()
        s.register(member)
        for (caps in listOf(PlatformCaps(true), PlatformCaps(false))) {
            val kinds = setOf(inputKind(member, s, caps), inputKind(null, s, caps))
            assertEquals(2, kinds.size)
        }
    }

    @Test
    fun 스냅샷_제외_멤버는_예외_소스만_읽지_않음() {
        val track = source()
        val page = source()
        val node = SnapshotExcludedNode(track)
        assertTrue(node.readsSource(page))
        assertFalse(node.readsSource(track))
        assertTrue(SnapshotExcludedNode(null).readsSource(track))
    }

    @Test
    fun 스냅샷_제외_요소_갱신은_바뀐_예외_소스를_노드에_반영() {
        val a = source()
        val b = source()
        val node = SnapshotExcludedNode(a)
        SnapshotExcludedElement(b).update(node)
        assertTrue(node.readsSource(a))
        assertFalse(node.readsSource(b))
    }
}

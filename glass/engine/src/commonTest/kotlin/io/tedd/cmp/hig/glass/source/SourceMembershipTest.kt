package io.tedd.cmp.hig.glass.source

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SourceMembershipTest {
    private class FakeMember : GlassMember {
        override val hiddenLayers: List<HideableLayer> = emptyList()
    }

    private val caps = PlatformCaps(liveLayerReference = true)

    @Test
    fun 조상_소스_전부에_멤버로_등록되어_바깥_소스_읽기도_숨김_스냅샷() {
        val member = FakeMember()
        val sheet = GlassSource()
        val page = GlassSource()
        val membership = SourceMembership(member)
        membership.bind(listOf(sheet, page))
        assertTrue(sheet.isMember(member))
        assertTrue(page.isMember(member))
        assertEquals(InputKind.SnapshotHidden, inputKind(member, page, caps))
        assertEquals(InputKind.SnapshotHidden, inputKind(member, sheet, caps))
    }

    @Test
    fun 해제하면_모든_소스에서_빠진다() {
        val member = FakeMember()
        val sheet = GlassSource()
        val page = GlassSource()
        val membership = SourceMembership(member)
        membership.bind(listOf(sheet, page))
        membership.clear()
        assertFalse(sheet.isMember(member))
        assertFalse(page.isMember(member))
        assertEquals(InputKind.Live, inputKind(member, page, caps))
    }

    @Test
    fun 다시_묶으면_빠진_소스만_해제된다() {
        val member = FakeMember()
        val a = GlassSource()
        val b = GlassSource()
        val membership = SourceMembership(member)
        membership.bind(listOf(a, b))
        membership.bind(listOf(b))
        assertFalse(a.isMember(member))
        assertTrue(b.isMember(member))
        assertEquals(1, b.memberCount)
    }
}

class GlassSourceSwapTest {
    private class CountingMember : GlassMember {
        override val hiddenLayers: List<HideableLayer> = emptyList()
        var rebinds = 0

        override fun rebindSources() {
            rebinds++
        }
    }

    @Test
    fun 소스_노드가_다른_소스로_바뀌면_옛_소스의_멤버가_재등록을_요청받는다() {
        val old = GlassSource()
        val next = GlassSource()
        val member = CountingMember()
        old.register(member)
        val node = GlassSourceNode(old)
        node.swapSource(next)
        assertEquals(1, member.rebinds)
        assertTrue(node.source === next)
    }

    @Test
    fun 같은_소스면_재등록하지_않는다() {
        val old = GlassSource()
        val member = CountingMember()
        old.register(member)
        GlassSourceNode(old).swapSource(old)
        assertEquals(0, member.rebinds)
    }
}

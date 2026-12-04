package io.tedd.cmp.hig.glass.source

import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.traverseAncestors
import io.tedd.cmp.hig.glass.ExperimentalGlassApi

/** 숨김 대상 층 시임. 렌더 효과가 걸린 층은 알파 0 만으로는 효과 연산이 남으므로 [effectSuppressed] 로 숨김 동안 효과도 끈다. */
internal interface HideableLayer {
    var alpha: Float

    var effectSuppressed: Boolean
        get() = false
        set(_) {}
}

internal fun GraphicsLayer.asHideable(): HideableLayer {
    val layer = this
    return object : HideableLayer {
        override var alpha: Float
            get() = layer.alpha
            set(value) {
                layer.alpha = value
            }
    }
}

/** 소스 서브트리 안 글래스. 숨김 층 = 노드 소유 층 − contentLayer. */
internal interface GlassMember {
    val hiddenLayers: List<HideableLayer>

    /** 이 글래스가 [source] 를 배경으로 읽는지. 읽지 않는 멤버(예: 페이지만 읽는 탭 사본 플래터)는 소스 기록 때 숨기지 않아 기록에 남는다. */
    fun readsSource(source: GlassSource): Boolean = true

    /** 조상 소스 노드의 소스가 다른 인스턴스로 바뀐 뒤 등록을 새 조상 소스로 갈아끼운다. */
    fun rebindSources() {}
}

/** 소스 입력 방식. */
internal enum class InputKind { Live, SnapshotHidden, SnapshotPlain }

/** 플랫폼 능력. liveLayerReference = 33+/iOS 의 층 직접 참조 가능 여부. */
internal data class PlatformCaps(val liveLayerReference: Boolean)

/** 읽는 글래스 단위 판정: 멤버는 숨김 스냅샷, 비멤버는 층 참조 가능이면 Live 아니면 숨김 없는 스냅샷. */
internal fun inputKind(reader: GlassMember?, source: GlassSource, platform: PlatformCaps): InputKind = when {
    reader != null && source.isMember(reader) -> InputKind.SnapshotHidden
    platform.liveLayerReference -> InputKind.Live
    else -> InputKind.SnapshotPlain
}

/** 조상 소스 노드 전부의 소스. 안쪽부터 바깥 순서. */
@OptIn(ExperimentalGlassApi::class)
internal fun DelegatableNode.ancestorGlassSources(): List<GlassSource> {
    val out = ArrayList<GlassSource>(2)
    traverseAncestors(GlassSourceNode.Key) { node ->
        if (node is GlassSourceNode) out.add(node.source)
        true
    }
    return out
}

/** 글래스 하나가 조상 소스 전부에 멤버로 등록된 상태. 등록은 [bind] 로 갈아끼우고 [clear] 로 전부 해제한다. */
internal class SourceMembership(private val member: GlassMember) {
    private var bound: List<GlassSource> = emptyList()

    val sources: List<GlassSource> get() = bound

    fun bind(sources: List<GlassSource>) {
        for (i in 0 until bound.size) if (!sources.contains(bound[i])) bound[i].unregister(member)
        for (i in 0 until sources.size) sources[i].register(member)
        bound = sources
    }

    fun clear() = bind(emptyList())
}

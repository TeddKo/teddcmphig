package io.tedd.cmp.hig.glass.source

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.node.EmptyLayerBlock

/** 읽는 글래스가 소스 원점 이동을 통지받는 시임. */
internal interface SourceReader {
    fun onSourceMoved(source: GlassSource)

    /** 지금 이 읽기 글래스가 소스를 실제로 소비하는지(스펙이 있어 효과를 그리는지). */
    val consuming: Boolean get() = true
}

/**
 * 글래스가 배경으로 읽는 소스의 식별 핸들.
 * 서브트리 기록 층, 변경 에포크, 서브트리 안 글래스(멤버) 목록을 가진다.
 * 층이 없는 인스턴스는 호스트 시험 전용이며 층 접근 시 예외.
 */
@ExperimentalGlassApi
@Stable
class GlassSource internal constructor(base: Color, layer: GraphicsLayer?) {
    /** 스냅샷 불투명화 색. 테마 변경 때 인스턴스를 바꾸지 않고 값만 갱신한다. */
    internal var base: Color = base
    internal constructor() : this(Color.Unspecified, null)

    private val recorded: GraphicsLayer? = layer
    private var pressRecorded: GraphicsLayer? = null
    private val epochState = mutableIntStateOf(0)
    private var counter = 0
    private val members = ArrayList<GlassMember>()

    /** 소스 내용 변경 횟수. 상태 읽기이므로 읽은 단계가 변경에 구독된다. */
    val epoch: Int get() = epochState.intValue

    internal val layer: GraphicsLayer
        get() = checkNotNull(recorded) { "소스 층 없음" }

    internal val memberCount: Int get() = members.size

    /** 소스 층 크기. 층이 없는 호스트 시험 인스턴스는 0. */
    internal val layerSize: IntSize get() = recorded?.size ?: IntSize.Zero

    /** 이 소스 노드의 루트 좌표 원점. 소스 노드가 위치 콜백마다 갱신하고, 읽는 글래스가 소스 층 좌표 G 를 계산하는 데 쓴다. */
    internal var rootOrigin: Offset = Offset.Zero

    private val readers = ArrayList<SourceReader>()

    /** 소스 노드 위치 콜백이 호출. 원점이 바뀐 때만 읽는 글래스들의 다시 그리기 훅을 상태 쓰기 없이 곧바로 부른다. */
    internal fun moveTo(origin: Offset) {
        if (origin == rootOrigin) return
        rootOrigin = origin
        for (i in 0 until readers.size) readers[i].onSourceMoved(this)
    }

    internal fun addReader(reader: SourceReader) {
        if (!readers.contains(reader)) readers.add(reader)
    }

    internal fun removeReader(reader: SourceReader) {
        readers.remove(reader)
    }

    internal val readerCount: Int get() = readers.size

    internal fun hasActiveReader(except: SourceReader? = null): Boolean {
        for (i in 0 until readers.size) if (readers[i] !== except && readers[i].consuming) return true
        return false
    }

    /** export 소스(글래스 노드가 기록하는 사본)인지. 홀드 해제의 export 에포크 구분에 쓴다. */
    internal var isExport: Boolean = false

    /** export 소스가 π=1 변형을 갖는 경우의 별도 층과 그 기록 동작. */
    internal var pressRecorder: (() -> Unit)? = null

    internal fun attachPressLayer(layer: GraphicsLayer?) {
        pressRecorded = layer
    }

    /** Press 변형 스냅샷이면 Press 전용 층(있을 때), 아니면 기본 층. */
    internal fun layerFor(press: Boolean): GraphicsLayer = if (press) pressRecorded ?: layer else layer

    /** [frame] 소스 좌표계에서 본 이 소스 원점의 위치. */
    internal fun offsetFrom(frame: GlassSource?): Offset =
        if (frame == null || frame === this) Offset.Zero else rootOrigin - frame.rootOrigin

    /** 등록된 멤버의 복사본. 순회 중 [unregister]·[register] 가 일어나도 안전하다. */
    internal fun membersSnapshot(): List<GlassMember> = members.toList()

    internal fun isMember(member: GlassMember): Boolean = members.contains(member)

    internal fun register(member: GlassMember) {
        if (!members.contains(member)) members.add(member)
    }

    internal fun unregister(member: GlassMember) {
        members.remove(member)
    }

    /** 에포크 +1. 읽기 관찰 없이 내부 카운터로만 증가. */
    internal fun bumpEpoch() {
        counter += 1
        epochState.intValue = counter
    }

    /** 소스 노드가 서브트리를 기록할 때마다 호출. */
    internal fun onRecorded() = bumpEpoch()

    private var primed = false

    /**
     * 층에 기록 이력이 없는 첫 기록 직전에만 true. 기록 중인 층은 이전 기록이 있어야 표시 목록이 유효해, 첫 기록 안에서 이 층을 읽는 서브트리 안 글래스(GL 경로)가
     * 층을 다시 기록시키며 같은 부모 층의 자식 추적이 중첩 종료되는 것을 막으려고 빈 기록을 한 번 먼저 남긴다.
     */
    internal fun consumePrime(): Boolean {
        val first = !primed
        primed = true
        return first
    }

    /**
     * 소스 서브트리 안 스크롤러의 이동·플링 프레임마다 에포크를 올리는 연결. 스크롤은 자식 층 속성만 바꿔 소스 기록이 돌지 않으므로 이 신호가 변경 판단이다.
     * 사후 단계에서 소비량이 있을 때만 올리며, 이벤트를 소비하지 않는다. 소비 없는 오버스크롤(스트레치)은 창 그리기 신호의 낮은 빈도 낡음 처리가 덮는다.
     */
    internal val scrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (consumed != Offset.Zero) bumpEpoch()
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            bumpEpoch()
            return Velocity.Zero
        }
    }

    private var savedAlphas = FloatArray(0)
    private var hideDepth = 0
    private var suppressDepth = 0

    private fun hideSavingAlphas() {
        var total = 0
        for (i in 0 until members.size) if (members[i].readsSource(this)) total += members[i].hiddenLayers.size
        if (savedAlphas.size < total) savedAlphas = FloatArray(total)
        var k = 0
        for (i in 0 until members.size) {
            if (!members[i].readsSource(this)) continue
            val layers = members[i].hiddenLayers
            for (j in 0 until layers.size) {
                savedAlphas[k++] = layers[j].alpha
                layers[j].alpha = 0f
            }
        }
    }

    private fun restoreSavedAlphas() {
        var k = 0
        for (i in 0 until members.size) {
            if (!members[i].readsSource(this)) continue
            val layers = members[i].hiddenLayers
            for (j in 0 until layers.size) layers[j].alpha = savedAlphas[k++]
        }
    }

    private fun setEffectsSuppressed(value: Boolean) {
        for (i in 0 until members.size) {
            if (!members[i].readsSource(this)) continue
            val layers = members[i].hiddenLayers
            for (j in 0 until layers.size) layers[j].effectSuppressed = value
        }
    }

    /**
     * 동기 제출 구간 전용: 블록 동안 멤버의 숨김 층 alpha 를 0 으로 두고 예외에도 저장해 둔 값으로 복원.
     * 중첩 호출은 가장 바깥 호출만 저장·복원하므로 안쪽 호출이 저장값을 0 으로 덮지 않는다.
     * [suppressEffects] 는 블록이 렌더 효과를 동기 래스터화하는 Skia 스냅샷 경로에서만 켜서 숨김 층의 효과도 함께 끈다.
     */
    internal inline fun <T> hideMembers(suppressEffects: Boolean = false, block: () -> T): T {
        hideMembersStart(suppressEffects)
        try {
            return block()
        } finally {
            hideMembersEnd(suppressEffects)
        }
    }

    @PublishedApi
    internal fun hideMembersStart(suppressEffects: Boolean) {
        if (hideDepth++ == 0) hideSavingAlphas()
        if (suppressEffects && suppressDepth++ == 0) setEffectsSuppressed(true)
    }

    @PublishedApi
    internal fun hideMembersEnd(suppressEffects: Boolean) {
        if (suppressEffects && --suppressDepth == 0) setEffectsSuppressed(false)
        if (--hideDepth == 0) restoreSavedAlphas()
    }
}

/**
 * 서브트리를 기록해 소스로 만드는 상태 생성. `base` 는 스냅샷 불투명화 색.
 * [base] 가 바뀌어도 같은 인스턴스를 유지한다: 인스턴스가 바뀌면 소스 노드만 새 소스를 가리키고 기존 멤버 글래스는 옛 소스에 등록된 채 남아,
 * 새 소스가 소스 층을 기록할 때 멤버 층을 숨기지 못해 글래스가 자기 층을 자기 안에 그리는 순환(RenderNode 무한 재귀, 네이티브 크래시)이 생긴다.
 */
@ExperimentalGlassApi
@Composable
fun rememberGlassSource(base: Color): GlassSource {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassSource(base, layer) }.also { it.base = base }
}

/** 서브트리를 소스 층에 기록하고 그대로 그리는 한정자. */
@ExperimentalGlassApi
fun Modifier.glassSource(source: GlassSource): Modifier = this.nestedScroll(source.scrollConnection) then GlassSourceElement(source)

/**
 * 소스 안에서 매 프레임 바뀌는 내용(트랙 채움·썸 위치 등)의 격리 한정자. 내용을 자기 층에 두어 상태 읽기·무효화가 소스 노드의 재기록으로 번지지 않게 하고,
 * 그려질 때마다 소스 에포크만 올려 홀드 해제 뒤·비홀드 구간의 스냅샷 갱신은 그대로 유지한다. 홀드 중에는 큐가 에포크 변경을 미루므로 제출은 0 이다.
 */
@ExperimentalGlassApi
fun Modifier.glassSourceVolatile(source: GlassSource): Modifier =
    this.graphicsLayer(EmptyLayerBlock).drawWithContent {
        drawContent()
        source.bumpEpoch()
    }

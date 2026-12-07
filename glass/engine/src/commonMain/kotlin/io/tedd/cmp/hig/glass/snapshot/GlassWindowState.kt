package io.tedd.cmp.hig.glass.snapshot

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import androidx.compose.ui.geometry.Size
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.node.TileRedrawStagger
import io.tedd.cmp.hig.glass.node.prewarmShapes
import io.tedd.cmp.hig.glass.source.GlassMember
import io.tedd.cmp.hig.glass.source.GlassSource
import io.tedd.cmp.hig.glass.decoration.DecorationCache
import io.tedd.cmp.hig.glass.decoration.RimCache
import io.tedd.cmp.hig.glass.shape.CornerMaskCache
import io.tedd.cmp.hig.glass.shape.ImageBitmapRasterizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 홀드 주인(컨트롤 단위 동일성). 마지막 토큰이 풀릴 때 onLastRelease 호출. frozen 주인은 소스가 그대로 움직이기만 하는 구간(페이지 전환)이라 갱신 제출과 창 그리기 신호를 모두 막는다. */
internal class HoldOwner(val frozen: Boolean = false, val onLastRelease: () -> Unit)

/**
 * 누름 한 번의 홀드 토큰. release 는 멱등이며 자기 토큰만 제거한다.
 * 정착 끝, 정착 코루틴 finally, 제스처 취소, onDispose, 노드 detach 에서 호출.
 */
@ExperimentalGlassApi
class HoldToken internal constructor(private val window: GlassWindowState, private val owner: HoldOwner) {
    internal var released = false
        private set

    fun release() {
        if (released) return
        released = true
        window.removeToken(owner)
    }
}

/**
 * 창 단위 상태: 홀더 수와 스냅샷 제출 큐. 메인 스레드 전용.
 * 홀더 수는 토큰을 하나 이상 가진 주인의 수.
 */
@ExperimentalGlassApi
class GlassWindowState internal constructor(
    snapshotter: Snapshotter,
    private val scope: CoroutineScope,
    minIntervalMs: Long = 66L,
    nowMs: () -> Long = MonotonicMillis(),
    schedule: (Long, () -> Unit) -> Unit = { delayMs, block -> scope.launch { delay(delayMs); block() } },
) {
    private val tokenCounts = HashMap<HoldOwner, Int>()

    /** 창 안 모든 글래스가 공유하는 코너 마스크·장식·림 캐시. 래스터 결과는 [scope] 로 돌아와 반영된다. */
    internal val masks by lazy(LazyThreadSafetyMode.NONE) { CornerMaskCache(ImageBitmapRasterizer, scope, Dispatchers.Default) }
    internal val decorations by lazy(LazyThreadSafetyMode.NONE) { DecorationCache(ImageBitmapRasterizer, scope, Dispatchers.Default) }
    internal val rims by lazy(LazyThreadSafetyMode.NONE) { RimCache(ImageBitmapRasterizer, scope, Dispatchers.Default) }

    /** 창 안 글래스들의 타일 도착 뒤 다시 그리기를 프레임에 나눠 몰림을 막는다. */
    internal val tileStagger = TileRedrawStagger()

    val holders: Int get() = tokenCounts.size
    private var frozenOwners = 0
    private var freezeEpoch by mutableIntStateOf(0)

    /**
     * 소스 내용이 그대로인 채 움직이기만 하는 구간인지. 이 동안은 창 그리기 신호도 낡음 신호가 아니고 갱신 제출도 없다.
     * 그리기 단계에서 읽으면 구간이 시작될 때 읽은 글래스가 다시 그려져 구운 층으로 바뀐다. 끝날 때는 다시 그리지 않아 구운 층이 다음 자연 그리기까지 유지된다.
     */
    val frozen: Boolean get() = freezeEpoch >= 0 && frozenOwners > 0

    /** [specs] 의 코너 마스크·그림자·림 키를 [size](px) 기준으로 미리 생성 요청해 드래그 중 키 생성을 없앤다. */
    internal fun prewarm(specs: List<GlassSpec>, size: Size, density: Float, rtl: Boolean) =
        prewarmShapes(masks, decorations, rims, specs, size, density, rtl)

    internal val queue = SnapshotQueue(this, snapshotter, scope, minIntervalMs, nowMs, schedule)

    internal fun hold(owner: HoldOwner): HoldToken {
        val n = tokenCounts[owner] ?: 0
        if (n == 0 && owner.frozen && frozenOwners++ == 0) freezeEpoch++
        tokenCounts[owner] = n + 1
        return HoldToken(this, owner)
    }

    internal fun removeToken(owner: HoldOwner) {
        val n = tokenCounts[owner] ?: return
        if (n > 1) {
            tokenCounts[owner] = n - 1
            return
        }
        tokenCounts.remove(owner)
        if (owner.frozen) frozenOwners--
        owner.onLastRelease()
        if (tokenCounts.isEmpty()) queue.onUnfrozen()
    }
}

/**
 * 컨트롤 하나의 홀드 핸들. press 는 누를 때마다 새 토큰을 발급.
 * 글래스 노드는 attach 때 자기 멤버 소스와 export 를 register 하고 detach 때 unregister.
 * 등록 노드가 마지막으로 해제될 때만 남은 토큰을 모두 release.
 */
@ExperimentalGlassApi
class GlassWindowHold internal constructor(private val window: GlassWindowState) {
    internal val windowState: GlassWindowState get() = window

    private class Registration(val node: GlassMember, val members: List<GlassSource>, val export: GlassSource?)

    private val owner = HoldOwner(onLastRelease = { bumpRegistered() })
    private val freezeOwner = HoldOwner(frozen = true, onLastRelease = {})
    private val tokens = ArrayList<HoldToken>()
    private val registrations = ArrayList<Registration>()

    fun press(): HoldToken {
        tokens.removeAll { it.released }
        val token = window.hold(owner)
        tokens.add(token)
        return token
    }

    /** 페이지 전환처럼 소스 내용은 그대로이고 위치만 움직이는 동안 구운 결과를 그대로 쓰게 하는 토큰. 끝나면 release. */
    fun freeze(): HoldToken = window.hold(freezeOwner)

    internal fun register(node: GlassMember, memberSource: GlassSource?, export: GlassSource?) {
        register(node, if (memberSource == null) emptyList() else listOf(memberSource), export)
    }

    internal fun register(node: GlassMember, memberSources: List<GlassSource>, export: GlassSource?) {
        registrations.add(Registration(node, memberSources, export))
    }

    internal fun unregister(node: GlassMember) {
        val index = registrations.indexOfFirst { it.node === node }
        if (index < 0) return
        if (registrations.size == 1) for (t in ArrayList(tokens)) t.release()
        registrations.removeAt(index)
    }

    private fun bumpRegistered() {
        for (i in 0 until registrations.size) {
            val r = registrations[i]
            for (k in 0 until r.members.size) {
                val m = r.members[k]
                if (!seenBefore(i, k, m)) m.bumpEpoch()
            }
            val x = r.export
            if (x != null && !r.members.contains(x) && !seenBefore(i, r.members.size, x)) x.bumpEpoch()
        }
    }

    private fun seenBefore(upToReg: Int, upToMember: Int, source: GlassSource): Boolean {
        for (j in 0 until upToReg) {
            val r = registrations[j]
            if (r.members.contains(source) || r.export === source) return true
        }
        val own = registrations[upToReg]
        for (k in 0 until minOf(upToMember, own.members.size)) if (own.members[k] === source) return true
        return false
    }
}

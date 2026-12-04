package io.tedd.cmp.hig.sample.catalog

/** 다크 모드 최종 값. 앱 안에서 고른 값 [override] 가 있으면 그 값, 없으면 시스템 값 [system]. */
fun resolveDark(system: Boolean, override: Boolean?): Boolean = override ?: system

/** 앱 안에서 고른 다크 값의 영속 저장소. 값이 없으면(null) 시스템 값을 따른다. */
interface DarkOverrideStore {
    fun load(): Boolean?

    /** [value] null 이면 저장된 값을 지워 시스템 테마 추종으로 되돌린다. */
    fun save(value: Boolean?)
}

/** 설정 세그먼트 인덱스(0 시스템, 1 라이트, 2 다크)에 대응하는 다크 값. */
fun overrideOfIndex(index: Int): Boolean? = when (index) {
    1 -> false
    2 -> true
    else -> null
}

/** 다크 값 [override] 에 대응하는 설정 세그먼트 인덱스. */
fun indexOfOverride(override: Boolean?): Int = when (override) {
    null -> 0
    false -> 1
    true -> 2
}

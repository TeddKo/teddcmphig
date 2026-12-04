package io.tedd.cmp.hig.sample.catalog

/** 다크 모드 최종 값. 앱 안에서 고른 값 [override] 가 있으면 그 값, 없으면 시스템 값 [system]. */
fun resolveDark(system: Boolean, override: Boolean?): Boolean = override ?: system

/** 앱 안에서 고른 다크 값의 영속 저장소. 값이 없으면(null) 시스템 값을 따른다. */
interface DarkOverrideStore {
    fun load(): Boolean?

    fun save(value: Boolean)
}

package com.titan.core.domain.fake

import java.lang.reflect.InvocationHandler
import java.lang.reflect.Proxy

/**
 * A [T] whose every call throws, for a fake to delegate to the members its tests never reach:
 * `class FakeX : XRepository by unused()`.
 */
inline fun <reified T : Any> unused(): T = unused(T::class.java)

/** [unused] for [type]. A member with a default body runs that body. */
fun <T : Any> unused(type: Class<T>): T {
    val handler = InvocationHandler { proxy, method, arguments ->
        if (method.isDefault) {
            InvocationHandler.invokeDefault(proxy, method, *arguments.orEmpty())
        } else {
            throw UnsupportedOperationException("${type.simpleName}.${method.name} is not faked here")
        }
    }
    return type.cast(Proxy.newProxyInstance(type.classLoader, arrayOf(type), handler))
}

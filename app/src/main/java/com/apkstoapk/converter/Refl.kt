package com.apkstoapk.converter

import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method

/** Small reflection helper so the app stays compatible with any version of the merge engine. */
object Refl {
    private fun wrap(c: Class<*>): Class<*> = if (!c.isPrimitive) c else when (c) {
        java.lang.Boolean.TYPE -> java.lang.Boolean::class.java
        java.lang.Integer.TYPE -> java.lang.Integer::class.java
        java.lang.Long.TYPE -> java.lang.Long::class.java
        java.lang.Float.TYPE -> java.lang.Float::class.java
        java.lang.Double.TYPE -> java.lang.Double::class.java
        java.lang.Short.TYPE -> java.lang.Short::class.java
        java.lang.Byte.TYPE -> java.lang.Byte::class.java
        java.lang.Character.TYPE -> java.lang.Character::class.java
        else -> c
    }

    private fun methods(c: Class<*>): List<Method> {
        val out = ArrayList<Method>(c.methods.asList())
        var k: Class<*>? = c
        while (k != null) { out.addAll(k.declaredMethods); k = k.superclass }
        return out
    }

    fun find(target: Any, name: String, args: Array<out Any?>): Method? =
        methods(target.javaClass).firstOrNull { m ->
            m.name == name && m.parameterTypes.size == args.size &&
                m.parameterTypes.indices.all { i ->
                    val a = args[i]
                    if (a == null) !m.parameterTypes[i].isPrimitive else wrap(m.parameterTypes[i]).isInstance(a)
                }
        }?.also { try { it.isAccessible = true } catch (_: Throwable) {} }

    fun call(target: Any?, name: String, vararg args: Any?): Any? {
        if (target == null) throw NullPointerException("target is null for $name")
        val m = find(target, name, args) ?: throw NoSuchMethodException("${target.javaClass.simpleName}.$name")
        try { return m.invoke(target, *args) } catch (e: InvocationTargetException) { throw e.targetException ?: e }
    }

    fun tryCall(target: Any?, name: String, vararg args: Any?): Any? =
        try { call(target, name, *args) } catch (_: Throwable) { null }

    /** returns true if the method existed and ran without exception */
    fun attempt(target: Any?, name: String, vararg args: Any?): Boolean =
        try { call(target, name, *args); true } catch (_: Throwable) { false }

    fun asList(o: Any?): List<Any> = when (o) {
        null -> emptyList()
        is Collection<*> -> o.filterNotNull()
        is Iterable<*> -> o.filterNotNull()
        is Iterator<*> -> { val l = ArrayList<Any>(); while (o.hasNext()) o.next()?.let { l.add(it) }; l }
        is Array<*> -> o.filterNotNull()
        else -> emptyList()
    }
}

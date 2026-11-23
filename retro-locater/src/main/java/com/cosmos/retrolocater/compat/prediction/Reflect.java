package com.cosmos.retrolocater.compat.prediction;

import java.lang.reflect.Array;
import java.lang.reflect.Field;

/**
 * Reads another mod's config fields by name, so prediction modules don't need that mod at build time.
 */
final class Reflect {

    private final Class<?> type;
    private final Object instance;

    private Reflect(Class<?> type, Object instance) {
        this.type = type;
        this.instance = instance;
    }

    /**
     * The static fields of a class
     */
    static Reflect statics(String className) throws ReflectiveOperationException {
        return new Reflect(Class.forName(className), null);
    }

    /**
     * The fields of the object held in a static field
     */
    static Reflect staticObject(String className, String fieldName) throws ReflectiveOperationException {
        Object value = Class.forName(className).getField(fieldName).get(null);
        if (value == null) {
            throw new NoSuchFieldException(className + "." + fieldName + " is not set");
        }
        return new Reflect(value.getClass(), value);
    }

    boolean bool(String name) throws ReflectiveOperationException {
        return field(name).getBoolean(instance);
    }

    int integer(String name) throws ReflectiveOperationException {
        return field(name).getInt(instance);
    }

    int[] ints(String name) throws ReflectiveOperationException {
        return (int[]) field(name).get(instance);
    }

    String[] strings(String name) throws ReflectiveOperationException {
        return (String[]) field(name).get(instance);
    }

    /**
     * Whether there is such a field, for settings only some versions have
     */
    boolean has(String name) {
        try {
            field(name);
            return true;
        } catch (NoSuchFieldException e) {
            return false;
        }
    }

    double real(String name) throws ReflectiveOperationException {
        return field(name).getDouble(instance);
    }

    /**
     * The length of an array field
     */
    int length(String name) throws ReflectiveOperationException {
        Object array = field(name).get(instance);
        return array == null ? 0 : Array.getLength(array);
    }

    private Field field(String name) throws NoSuchFieldException {
        Field field = type.getField(name);
        field.setAccessible(true);
        return field;
    }

}

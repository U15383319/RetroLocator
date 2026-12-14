package com.cosmos.retrolocater.compat.prediction;

import java.lang.reflect.Array;
import java.lang.reflect.Field;

/**
 * Reads another mod's config fields by name without compile-time mod dependencies.
 */
public final class Reflect {

    private final Class<?> type;
    private final Object instance;

    private Reflect(Class<?> type, Object instance) {
        this.type = type;
        this.instance = instance;
    }

    public static Reflect statics(String className) throws ReflectiveOperationException {
        return new Reflect(Class.forName(className), null);
    }

    public static Reflect staticObject(String className, String fieldName) throws ReflectiveOperationException {
        Object value = Class.forName(className).getField(fieldName).get(null);
        if (value == null) {
            throw new NoSuchFieldException(className + "." + fieldName + " is not set");
        }
        return new Reflect(value.getClass(), value);
    }

    public static Reflect of(Object instance) {
        return new Reflect(instance.getClass(), instance);
    }

    public boolean bool(String name) throws ReflectiveOperationException {
        return field(name).getBoolean(instance);
    }

    public int integer(String name) throws ReflectiveOperationException {
        return field(name).getInt(instance);
    }

    public int[] ints(String name) throws ReflectiveOperationException {
        return (int[]) field(name).get(instance);
    }

    public String[] strings(String name) throws ReflectiveOperationException {
        return (String[]) field(name).get(instance);
    }

    public Object object(String name) throws ReflectiveOperationException {
        return field(name).get(instance);
    }

    public boolean has(String name) {
        try {
            field(name);
            return true;
        } catch (NoSuchFieldException e) {
            return false;
        }
    }

    public double real(String name) throws ReflectiveOperationException {
        return field(name).getDouble(instance);
    }

    public int length(String name) throws ReflectiveOperationException {
        Object array = field(name).get(instance);
        return array == null ? 0 : Array.getLength(array);
    }

    private Field field(String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Field field = c.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }

}

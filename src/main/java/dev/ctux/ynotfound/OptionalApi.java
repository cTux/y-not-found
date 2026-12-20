package dev.ctux.ynotfound;

import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

// Resolve optional APIs only after the mod or block has been identified.
final class OptionalApi {
    // Reuse getters across storage entries without retaining any live inventory values.
    private static final ClassValue<ConcurrentHashMap<String, Method>> GETTERS = new ClassValue<>() {
        protected ConcurrentHashMap<String, Method> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };
    private OptionalApi() {}
    static Object field(String type, String name) {
        try {
            return Class.forName(type).getField(name).get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unsupported optional field " + name, e);
        }
    }

    static Object call(Object receiver, String method) {
        return call(receiver, method, null, null);
    }
    static Object call(Object receiver, String method, Class<?> parameter, Object arg) {
        try {
            Class<?> type = receiver instanceof String name ? Class.forName(name) : receiver.getClass();
            Object target = receiver instanceof String ? null : receiver;
            var getters = parameter == null ? GETTERS.get(type) : null;
            Method m = getters == null ? null : getters.get(method);
            if (m == null) {
                m = parameter == null ? type.getMethod(method) : type.getMethod(method, parameter);
                if (!m.canAccess(target)) m.trySetAccessible();
                if (getters != null) getters.put(method, m);
            }
            return parameter == null ? m.invoke(target) : m.invoke(target, arg);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unsupported optional API " + method, e);
        }
    }
}

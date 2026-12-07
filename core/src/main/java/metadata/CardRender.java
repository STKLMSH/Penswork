package metadata;

import model.metadata.Card;
import model.metadata.CardField;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.StringJoiner;

public final class CardRender {
    public String render(Object entity) {
        Class<?> type = Objects.requireNonNull(entity, "Нужен объект карточки").getClass();
        Card card = type.getDeclaredAnnotation(Card.class);
        if (card == null) {
            throw new IllegalArgumentException("Нет @Card у " + type.getSimpleName());
        }
        StringJoiner text = new StringJoiner("\n").add(card.title());
        for (Method method : cardMethods(type)) {
            CardField field = method.getAnnotation(CardField.class);
            Object value = readValue(entity, method);
            if (value instanceof Optional<?> optional) {
                value = optional.orElse(null);
            }
            text.add(field.label() + ": " + Objects.toString(value, "—"));
        }
        return text.toString();
    }

    private List<Method> cardMethods(Class<?> type) {
        var methods = new ArrayList<Method>();
        var usedOrders = new HashSet<Integer>();
        for (Method method : type.getMethods()) {
            CardField field = method.getAnnotation(CardField.class);
            if (field == null || method.isBridge()) {
                continue;
            }
            if (Modifier.isStatic(method.getModifiers())
                    || method.getParameterCount() != 0
                    || method.getReturnType() == void.class) {
                throw new IllegalArgumentException("Неверная сигнатура @CardField: " + method);
            }
            if (!usedOrders.add(field.order())) {
                throw new IllegalArgumentException(
                        "Повторяется порядок поля: " + field.order());
            }
            methods.add(method);
        }
        if (methods.isEmpty()) {
            throw new IllegalArgumentException(
                    "Нет публичных @CardField у " + type.getSimpleName());
        }
        methods.sort(Comparator.comparingInt(m -> m.getAnnotation(CardField.class).order()));
        return methods;
    }

    private Object readValue(Object entity, Method method) {
        try {
            return method.invoke(entity);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Нет доступа к " + method.getName(), e);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(
                    "Не удалось прочитать " + method.getName(), e.getCause());
        }
    }
}
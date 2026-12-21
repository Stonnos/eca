package eca.util;

import lombok.experimental.UtilityClass;

/**
 * Text utility class.
 *
 * @author Roman Batygin
 */
@UtilityClass
public class MessageTextUtils {

    public static final String MODEL_EMPTY_DATASET = """
            <html>
                <b>Исходные данные отсутствуют в файле модели</b><br>
                Модель сохранена в облегчённом серверном формате<br>
                (содержит только веса и итоговые метрики).
            </html>
            """;

}

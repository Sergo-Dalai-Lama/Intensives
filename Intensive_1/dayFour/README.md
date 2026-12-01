# Темы и цели четвертого дня интенсива. Результаты их выполнения

Без сети
Подготовка к обмену сообщениями

Цель: научиться работать с JSON как с форматом передачи данных, а не просто как со строкой.
Здесь пока не используется Socket. Будем моделировать передачу сообщений через обычные методы и коллекции.
Теория: 
1. Разобрать на примере Gson.
2. Сериализация объекта в JSON.
3. Десериализация JSON в объект.
4. Вложенные объекты.
5. Списки и коллекции.
6. Enum.
7. record и обычные классы DTO.
8. Отсутствующие и дополнительные поля. 
9. null и значения по умолчанию.
10. Невалидный JSON.
11. Версионирование формата сообщений.

# 1. Разобрать на примере Gson

Gson - библиотека java для преобразования java объектов в json и обратно. Не самая современная библиотека и почти не 
используется в проектах. Применяется разве что только в учебных. Ныне стандарт для java это jackson 3. 
Часто используемые настройки gson:

| Метод/класс                                      | Для чего используется                        |
|--------------------------------------------------|----------------------------------------------|
| new Gson()/new GsonBuilder()                     | Создание экземпляра                          |
| toJson(Object)                                   | Object → Json                                |
| fromJson(String, Class)                          | Json → Object                                |
| fromJson(String, Type)/fromJson(..., TypeToken)  | Для generic-типов                            |
| toJson(Object, Appendable)/fromJson(Reader, ...) | Работа с потоками (файлы, сокеты и т.д.)     |
| JsonParser.parseString()+JsonElement             | Tree-модель (динамический разбор без класса) |

Часто используемы настройки:
```java
Gson gson = new GsonBuilder()
        .setPrettyPtinting()//красивый вывод
        .serializeNulls()//сериализация null-полей
        .setDateFormat()//формат даты
        .setFieldNamingPolicy()//управление именами полей
        .excludeFieldsWithoutExposeAnnotation()//только поля с Expose
        .registerTypeAdapter()//кастомная сериализация/десериализация
        .create();//создать
```

# 2. Сериализация объекта в JSON

Сериализация - это перевод объекта в строку Json. Нужен для передачи данных на диск или обмен между серверами/клиентами.
Объект сериализуется с помощью кода
```java
Gson gson = new Gson();
String objectSerialize = gson.toJson(object);
```

# 3. Десериализация JSON в объект

Десериализация - обратный перевод строки json в object.
Работа с сериализацией и десериализацией необходима потому что объект хранится на конкретной JVM и не может быть 
передан напрямую между разными модулями, разными программами, разными машинам. Требуется понятный для любого приемника
тип данных, с которым можно работать. Так же json нужен для оптимизации передаваемых данных. Позволяет не пересылать
бизнес-логику или тяжелые не очень нужные данные, а так же не передавать зависимости и внутренние критичные объекты.

# 4. Вложенные объекты

```java
class User {
    String name;
    long id;
}
class ChatMessage{
    String from;
    String message;
}
User uLayla = new User("Layla",264);
ChatMessage cmsg = new ChatMessage(uLayla,"msg"); 
String json = gson.toJson(cmsg);
//{"from":{"name": Layla,"id":264},"message": msg}
ChatMessage back = gson.fromJson(cmsg, ChatMessage.class);
```
Не использовать циклические ссылки. Например, если А вложен в Б, Б вложен в А - gson уйдет в рекурсию и упадет с ошибкой
StackOverFlowError. Глубоко вложенные объекты очень сильно увеличивают размеры json-файла и время парсинга. Null во 
вложенном объекте {"user": null} и отсутствие поля обрабатывается по-разному.

# 5. Списки и коллекции

```java
import java.util.List;

class Room {
    private String name;
    private List<User> participants;

    List<User> users
    List.of(new User("Layla"),
    new User("Anna"));
    
    Room newRoom = new Room("general",users);
    String json = gson.toJson(newRoom);
    Room restored = gson.fromJson(newRoom,Room.class);
}
```
Для сложных generic-типов лучше использовать TypeToken
```java
Type listType = new TypeToken<List<Users>>(){}.getType();
List<User> list = gson.fromJson(jsonArray,listType);
```


# 6. Enum
По умолчанию сериализуется имя константы. Передается в сериализацию "NAME", если будет name, gson выдаст ошибку. 
Добавление новой константы ломает старых клиентов, если они не могут ее игнорировать.
Удаление константы ломает десериализацию старых сообщений. Часто хотят сериализовать не имя, а число или код.

Решения:
- использовать метку @SerializedName на константах
- использовать кастомный TypeAdapter
- отдельное поле code и метод fromCode()

```java
import javax.swing.plaf.PanelUI;
import java.awt.*;

//@SerializedName на константах
public enum MessageType {
    @SerializedName("chat")
    CHAT,
    @SerializedName("sys")
    SYSTEM
}

public class Message {
    private MessageType type;
    private String text;
}

Message message = new Message(MessageType.CHAT,"text");
String json = gson.toJson(message);
Message restored = gson.fromJson(json, MessageType.class);
```
Если в gson придет неизвестное значение, то он выбросит исключение.

Кастомный адаптер нужен, если логика сложнее, чем просто подставить строку/число (например, игнорировать регистр,
поддерживать несколько вариантов, логирование).

```java
import java.io.IOException;

public enum Status {
    ACTIVE(1),
    INACTIVE(0),
    BANNED(3)

    private int code;

    public Status(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }
    }

public class StatusAdapter extends TypeAdapter<Status> {
    @Override
    public void writer(JsonWriter out, Status status) throws IOException {
        if (status == null) {
            out.nullValue();
            return;
        }
        out.value(status.getCode());//пишем число
    }

    @Override
    public Status read(JsonReader in) throws IOException {
        if (in.peek() == JsonToken.NULL) {
            in.nextNull();
            return null;
        }
        int code = in.nextInt();
        for (Status status: Status.values()){
            if (status.getCode() == code){
                return status;
            }
        }
        throw new JsonParseException("Unknown code: "+code);
    }
}
//регистрация
Gson gson = new GsonBuilder()
        .registerTypeAdapter(Status.class,new StatusAdapter())
        .create();
```
Теперь в новом json будет не {"Status": "ACTIVE"}, а {"Status": 1}

# 7. record и обычные классы DTO

Когда работа идет с обычным классом, то нужна мутабельность, контроль, использование сеттеров, совместимость со старым 
кодом, поэтому он не очень подходит для json-обработки. Для нее лучше всего использовать record. Он идеален для него,
потому что иммутабелен, автоматически генерируются геттеры, toString()/equals/hashCode, простой. DTO -
Data Transfer Object - объект передачи данных.

```java
public record ChatMessageRecord(
        String from,
        String text,
        MessageType type,
        long timestamp
) {
}

ChatMeccageRecord cmr = new ChatMessageRecord("Layla", "new text", MessageType.CHAT, System.currentTimeMillis());
String json = gson.toJson(cmr);
ChatMessageRecord back = gson.fromJson(json,ChatMessageRecord.class);
```
Если в json нет поля, которое есть в record - gson передаст null (или 0 для примитивов) в конструктор. Если конструктор 
не умеет обрабатывать эти значения, то код упадет.
Нельзя легко сделать "частичный" объект.
Наследование ограничено - record не может наследоваться от класса.

# 8. Отсутствующие и дополнительные поля

Отсутствующие поля для десериализации:
- для объектов - null
- для примитивов 0/false/'\0'

Дополнительные поля игнорируются при десериализации. Это удобно, когда протокол эволюционирует - старые клиенты не 
упадут, если сервер добавит новое поле. Если требуется свое поведение, то его реализовывать через TypeAdaptor или 
использовать другую библиотеку.

# 9. null и значения по умолчанию

По умолчанию gson не включает поля в json: если text==null, то просто не будет поля text. Чтобы включать - использовать
serializeNulls().
При десериализации:
- отсутствующее поле - null (default для примитивов)
- "field": null - null
Часто по умолчанию в DTO задают значение по умолчанию в конструкторе record.

# 10. Невалидный JSON

Всегда оборачивать десериализацию в try-catch для ловли ошибок и исключений.
```java
try {
    Message msg = gson.fromJson(json, Object.class);
} catch (JsonSyntaxException e){
    //невалидный json
            System.out.println("Ошибка парсинга: "+e.getMessage());
}
```

# 11. Версионирование формата сообщений

Версионирование нужно для того, чтобы сервисы в распределенной системе могли безопасно обновляться и развиваться
независимо друг от друга, не нарушая при этом обмен данными.

Когда один сервис (сервер) начинает отправлять сообщения в новом формате, клиент, который еще не перешел на новую 
систему при версионировании может корректно обрабатывать несовпадение.

Практические подходы:
- поле version в DTO
- разные классы для разных версий +фабрика/адаптер
- @SerialisedName({alternate=...) для переименования полей
- совместимость - новые поля опциональны, старые не удаляются сразу.

```java
public record MesageEnvelope(
  int version,
  Strig type,
  JsonElement payLoad
){}
//при получении:
MessageEnvelope msge = gson.fromJson(json,MesageEvenlope.class);
switch (mgse.version) {
    case 1 -> handle1(gson.fromJson(msge.payLoad,MesageEnvelope.class));
    case 2 -> handle2(gson.fromJson(msge.payLoad,MesageEnvelope.class));
    default -> throw new Exception("Unknow version");
        }
```

# Задача

Смоделировать систему обмена сообщениями без сети.

Создать иерархию/набор DTO:
- User
- Message (с enum MessageType: CHAT, SYSTEM, JOIN)
- Room (со списком участников)
- Обёртка Envelope с полем version и полезной нагрузкой.

Реализуй «транспорт»:
- Метод String send(Object message) — сериализует и «отправляет» (кладёт в List<String> или просто возвращает). 
- Метод Object receive(String json) — десериализует с обработкой ошибок и версией.

Проверь сценарии:
- Вложенные объекты + список. 
- Enum. 
- null и отсутствие полей. 
- Лишние поля в JSON. 
- Невалидный JSON. 
- Сообщения разных версий. 
- Добавить обработку JsonSyntaxException и логирование проблемных сообщений.
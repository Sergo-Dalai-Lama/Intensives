# Темы и цели пятого дня интенсива. Результаты их выполнения

Отправка сообщений и многопоточная запись
Моделирование клиента. Очереди и синхронизация.

Цель: понять, как отправлять разные сообщения одному получателю, как обеспечивать целостность сообщений и что 
происходит, когда несколько потоков одновременно пытаются что-то отправить.

Здесь надо создать виртуального получателя — обычный Java-объект, который принимает сообщения. 
Никаких сетевых соединений.

Представим, что есть получатель - обычный java-объект.
```java
public class MessageRecipient{
    private final String name;
    public MessageRecipient(String name){
        this.name = name;
    }
    public void receive(String message){
        System.out.println("Пользователь "+name+" получил сообщение "+message);
        //можно будет добавить другую обработку сообщений
    }
}
```
Все клиенты (потоки) просто вызывают receive у одного объекта.
Когда вызываем один и тот же метод, то возникает классическая гонка race condition, поэтому надо использовать 
очереди+synchronized-методы.

```java
import java.util.concurrent.BlockingDeque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MessageRecepient {
    private final BlockingDeque<String> queue = new ArrayBlockingQueue<>(1000);
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    public MessageRecepient(){
        executorService.submit(this::consume);
    }
    public void send(String message){
        queue.put(message);//блокируется, если очередь полная
    }
    private void consume(){
        try {
            while (!Thread.currentThread().interrupt()){
                String msg = queue.take();//ждет, когда появится сообщение
                handle(msg);
            }
        } catch(InterruptedException e){
            Thread.currentThread().interrupt();
        }
    }
    private void handle(String message){
        System.out.println("Получено сообщение: "+message);
    }
    public void shutdown(){
        executorService.shutdown();
    }
}
```
Отправители не блокируют друг друга надолго, можно контролировать порядок обработки, легко добавлять приоритеты,
сериализацию и т.д. хорошо масштабируется.

Дя нескольких отправителей реализация выглядит так

```java
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class Demo {
    static void main(String[] args) {
        MessageRecepient recepient = new MessageRecepient();
        ExecutorService senders = Executors.newFixedThreadPool(4);
        for (int i = 0; i < 4; i++) {
            final int id = i;
            senders.submit(() -> {
                for (int j = 0; j < 5; j++) {
                    try {
                        String msg = "Сообщение от потока " + id + ". №" + j;
                        recepient.send(msg);
                        Thread.sleep(10);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            });
        }
        senders.shutdown();
        senders.awaitTermination(5, TimeUnit.SECONDS);
        Thread.sleep(100);
        recepient.shutdown();
    }
}
```


package org.daySix;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import org.w3c.dom.css.Counter;

import java.util.concurrent.*;

public class Main {
    static void main() {
        ExecutorService executorTreeUsers = Executors.newFixedThreadPool(3);
        BlockingQueue<String> bigQueue = new LinkedBlockingDeque<>();//очередь сообщений от всех пользователей
        //в потоке три пользователя
        CompletableFuture<Void> future1 = CompletableFuture.runAsync(() -> {
            //создали пользователя
            User user1 = new User(ThreadLocalRandom.current().nextInt(100), "Layla");
            //указали версии сообщений и перевели в json
            String userMessageJson1 = new Gson().toJson(new MessageEnvelope(1,user1.getMessage()));
            String userMessageJson2 = new Gson().toJson(new MessageEnvelope(1,user1.getMessage()));
            //добавили в большую очередь всех сообщений
            bigQueue.add(userMessageJson1);
            bigQueue.add(userMessageJson2);
        }, executorTreeUsers);
        CompletableFuture<Void> future2 = CompletableFuture.runAsync(() -> {
            User user2 = new User(ThreadLocalRandom.current().nextInt(100), "Anna");
            String userMessageJson1 = new Gson().toJson(new MessageEnvelope(1,user2.getMessage()));
            String userMessageJson2 = new Gson().toJson(new MessageEnvelope(1,user2.getMessage()));
            bigQueue.add(userMessageJson1);
            bigQueue.add(userMessageJson2);
        }, executorTreeUsers);
        CompletableFuture<Void> future3 = CompletableFuture.runAsync(() -> {
            User user3 = new User(ThreadLocalRandom.current().nextInt(100), "Alice");
            String userMessageJson1 = new Gson().toJson(new MessageEnvelope(1,user3.getMessage()));
            String userMessageJson2 = new Gson().toJson(new MessageEnvelope(1,user3.getMessage()));
            bigQueue.add(userMessageJson1);
            bigQueue.add(userMessageJson2);
        }, executorTreeUsers);

        //(имитация отправки с клиента - приема на сервере сообщения)

        ExecutorService executorReceiver = Executors.newSingleThreadExecutor();
        ExecutorService executorTwoVersionReceiver = Executors.newFixedThreadPool(2);
        BlockingQueue<Message> bigQueueReceiver = new LinkedBlockingQueue<>();
        CompletableFuture<Void> futureReceiver = CompletableFuture.runAsync(() -> {
            String jsonReceiver = bigQueue.poll();
            if (jsonReceiver != null) {
                MessageEnvelope  menvReceiver = new Gson().fromJson(jsonReceiver,MessageEnvelope.class);
                //вытащить из очереди json-файл
                //вычислить версию api
                //отправить в отдельный поток, привязанный к версии
                switch (menvReceiver.version()){
                    case 1 -> {
                        CompletableFuture.runAsync(() -> {
                            Message messageReceiver = new Gson().fromJson(menvReceiver.message(),Message.class);
                            bigQueueReceiver.add(messageReceiver);
                        },executorTwoVersionReceiver);
                    }
                    default -> System.err.println("Неизвестная версия: "+menvReceiver.version());
                }
            }
        },executorReceiver);
        //создать три очереди от трех отправителей на стороне получателя
        BlockingQueue<Message> userQueue1 = new LinkedBlockingQueue<>();
        BlockingQueue<Message> userQueue2 = new LinkedBlockingQueue<>();
        BlockingQueue<Message> userQueue3 = new LinkedBlockingQueue<>();
        ConcurrentHashMap<Integer,LinkedBlockingQueue<Message>> userQueueMap = new ConcurrentHashMap<>();
        ExecutorService executorTreeUserReceiver = Executors.newSingleThreadExecutor();
        //вытащить сообщение и поместить в парную очередь в отдельный поток
        CompletableFuture<Void> futureUserReceiver = CompletableFuture.runAsync(() -> {
            //вытащили из общей очереди сообщение
            Message messageReceiver = bigQueueReceiver.poll();
            switch (messageReceiver){
                case Message1(int senderID, int receiverID, MessageType type, String text) -> {
                }
                case Message2(int senderID, int receiverID, MessageType type, String text) ->  {

                }
            }
        },executorTreeUserReceiver);
        //дождаться заполнения очереди
        //перевести из json в сообщение
        //открыть сообщение у получателя
    }

}
enum MessageType{
    MESSAGE_TYPE1,
    MESSAGE_TYPE2,
    MESSAGE_TYPE3
}

class User{
    private final int ID;
    private final String name;
    private final ArrayBlockingQueue<JsonElement> queue = new ArrayBlockingQueue<>(2);//очередь сообщений от одного пользователя
//пользователь в потоке создает очередь по 2 сообщения двум случайным пользователям
    public User(int ID, String name){
        this.ID = ID;
        this.name = name;
        ExecutorService executorGeneratorMessage = Executors.newSingleThreadExecutor();
        CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
            //здесь создание самих сообщений пользователем 1
            JsonElement jsonMessage1 = sendMessage(ThreadLocalRandom.current().nextInt(101,99),"text message 1",MessageType.MESSAGE_TYPE1);
            JsonElement jsonMessage2 = sendMessage(ThreadLocalRandom.current().nextInt(101,99),"text message 2",MessageType.MESSAGE_TYPE2);
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            queue.add(jsonMessage1);
            queue.add(jsonMessage2);
        }, executorGeneratorMessage);

    }
    public int getID(){
        return ID;
    }
    public String getName(){
        return name;
    }
    private JsonElement sendMessage(int receiverID, String text, MessageType messageType){
        Message1 message = new Message1(this.ID,receiverID,messageType,text);
        Gson gson = new Gson();
        return gson.toJsonTree(message);
    }
    public JsonElement getMessage(){
        if (queue.isEmpty()){
            return null;
        }
        return queue.poll();
    }
}

sealed interface Message
    permits Message1,Message2 {}

record Message1(
        int senderID,
        int receiverID,
        MessageType type,
        String text
) implements Message {}
record Message2(
        int senderID,
        int receiverID,
        MessageType type,
        String text
) implements Message {}

record MessageEnvelope(
        int version,
        JsonElement message
) {
}
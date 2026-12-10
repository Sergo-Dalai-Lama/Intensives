package org.daySix;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonSyntaxException;

import java.util.UUID;
import java.util.concurrent.*;

public class Main {

    //ВСЁ ПЕРЕПИСАТЬ В ОТДЕЛЬНЫЕ МЕТОДЫ
    
    static void main() throws InterruptedException {
        ExecutorService executorTreeUsers = Executors.newFixedThreadPool(3);
        BlockingQueue<String> bigQueue = new LinkedBlockingDeque<>();//очередь сообщений от всех пользователей
        //в потоке три пользователя
        CompletableFuture<Void> future1 = CompletableFuture.runAsync(() -> {
            //создали пользователя
            User user1 = new User(ThreadLocalRandom.current().nextInt(100), "Layla");
            //указали версии сообщений и перевели в json
            String userMessageJson1 = new Gson().toJson(new MessageEnvelope(1,1,user1.getMessage()));
            String userMessageJson2 = new Gson().toJson(new MessageEnvelope(1,2,user1.getMessage()));
            System.out.println("User "+user1.getName()+"its ID "+user1.getID());
            //добавили в большую очередь всех сообщений
            bigQueue.add(userMessageJson1);
            bigQueue.add(userMessageJson2);
        }, executorTreeUsers);
        CompletableFuture<Void> future2 = CompletableFuture.runAsync(() -> {
            User user2 = new User(ThreadLocalRandom.current().nextInt(100), "Anna");
            System.out.println("User "+user2.getName()+"its ID "+user2.getID());
            String userMessageJson1 = new Gson().toJson(new MessageEnvelope(1,1,user2.getMessage()));
            String userMessageJson2 = new Gson().toJson(new MessageEnvelope(1,2,user2.getMessage()));
            bigQueue.add(userMessageJson1);
            bigQueue.add(userMessageJson2);
        }, executorTreeUsers);
        CompletableFuture<Void> future3 = CompletableFuture.runAsync(() -> {
            User user3 = new User(ThreadLocalRandom.current().nextInt(100), "Alice");
            System.out.println("User "+user3.getName()+"its ID "+user3.getID());
            String userMessageJson1 = new Gson().toJson(new MessageEnvelope(1,1,user3.getMessage()));
            String userMessageJson2 = new Gson().toJson(new MessageEnvelope(1,2,user3.getMessage()));
            bigQueue.add(userMessageJson1);
            bigQueue.add(userMessageJson2);
        }, executorTreeUsers);
        future1.join();
        future2.join();
        future3.join();
        executorTreeUsers.shutdown();
        Thread.sleep(200);
        System.out.println("Messages sends");

        //(имитация отправки с клиента - приема на сервере сообщения)
        ExecutorService executorReceiver = Executors.newSingleThreadExecutor();//поток приема сообщений
        ExecutorService executorTwoVersionReceiver = Executors.newFixedThreadPool(1);//поток для раздельной обработки двух версий api
        BlockingQueue<Message> bigQueueReceiver = new LinkedBlockingQueue<>();//очередь для сбора всех сообщений
        CompletableFuture<Void> futureReceiver = CompletableFuture.runAsync(() -> {
            String jsonReceiver = bigQueue.poll();
            if (jsonReceiver != null) {
                Gson gson = new Gson();
                MessageEnvelope  menvReceiver = gson.fromJson(jsonReceiver,MessageEnvelope.class);
                //вытащить из очереди json-файл
                //вычислить версию api
                //отправить в отдельный поток, привязанный к версии
                switch (menvReceiver.version()){
                    case 1 -> {//пока одна версия код выглядит так, по мере добавления версий надо будет добавлять
                        // дополнительные case
                        CompletableFuture.runAsync(() -> {
                            Message messageReceiver = null;
                            switch (menvReceiver.classMessage()){
                                case 1:
                                    try {
                                        messageReceiver = gson.fromJson(menvReceiver.message(), Message1.class);
                                    } catch (JsonSyntaxException e) {
                                        throw new JsonSyntaxException(e);
                                    }
                                    break;
                                case 2:
                                    try {
                                        messageReceiver = gson.fromJson(menvReceiver.message(), Message2.class);
                                    } catch (JsonSyntaxException e) {
                                        throw new JsonSyntaxException(e);
                                    }
                                    break;
                            }
                            bigQueueReceiver.add(messageReceiver);
                        },executorTwoVersionReceiver)
                                .join();

                    }
                    default -> System.err.println("Неизвестная версия: "+menvReceiver.version());
                }
            }
        },executorReceiver);//вытащили из новой очереди сообщения
        futureReceiver.join();
        executorTwoVersionReceiver.shutdown();
        executorReceiver.shutdown();
        Thread.sleep(200);


        //создать три очереди от трех отправителей на стороне получателя
        //здесь собирать пары сообщений
        BlockingQueue<Message> userQueue1 = new LinkedBlockingQueue<>();
        BlockingQueue<Message> userQueue2 = new LinkedBlockingQueue<>();
        BlockingQueue<Message> userQueue3 = new LinkedBlockingQueue<>();
        //мапа для выделения сообщений пары по их индивидуальному ключу
        ConcurrentHashMap<String,LinkedBlockingQueue<Message>> userPairQueueMap = new ConcurrentHashMap<>();
        ExecutorService executorTreeUserReceiver = Executors.newSingleThreadExecutor();
        //вытащить сообщение и поместить в парную очередь в отдельный поток
        CompletableFuture<Void> futureUserReceiver = CompletableFuture.runAsync(() -> {
            //вытащили из общей очереди сообщение
            Message messageReceiver = bigQueueReceiver.poll();
            switch (messageReceiver){
                case Message1(int senderID, int receiverID,String pairID, MessageType type, String text) -> {

                }
                case Message2(int senderID, int receiverID,String pairID, MessageType type, String text) ->  {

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
    private final String pairID = UUID.randomUUID().toString();;
    private final ArrayBlockingQueue<JsonElement> queue = new ArrayBlockingQueue<>(2);//очередь сообщений от одного пользователя
//пользователь в потоке создает очередь по 2 сообщения двум случайным пользователям
    public User(int ID, String name){
        this.ID = ID;
        this.name = name;

        ExecutorService executorGeneratorMessage = Executors.newSingleThreadExecutor();
        CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
            //здесь создание самих сообщений пользователем 1
            int receiverID1 = ThreadLocalRandom.current().nextInt(101,200);
            int receiverID2 = ThreadLocalRandom.current().nextInt(101,200);
            String text1 = "Text message 1";
            String text2 = "Text message 2";
            Message message1 = new Message1(this.ID,receiverID1,pairID,MessageType.MESSAGE_TYPE1,text1);
            Message message2 = new Message2(this.ID,receiverID2,pairID,MessageType.MESSAGE_TYPE2,text2);
            JsonElement jsonMessage1 = sendMessage(message1);
            JsonElement jsonMessage2 = sendMessage(message2);

            queue.add(jsonMessage1);
            queue.add(jsonMessage2);
        }, executorGeneratorMessage);
        future.join();
        executorGeneratorMessage.shutdown();
    }
    public int getID(){
        return ID;
    }
    public String getName(){
        return name;
    }
    private JsonElement sendMessage(Message message){
        Gson gson = new Gson();
        return switch (message) {
            case Message1(int senderID, int receiverID, String pairID, MessageType type, String text) ->
                    gson.toJsonTree(message);//в данном случае одинаковый вывод, но может быть разный, если объекты
            // достаточно сильно различаются
            case Message2(int senderID, int receiverID, String pairID, MessageType type, String text) ->
                    gson.toJsonTree(message);
        };

    }
    public JsonElement getMessage(){
        if (queue.isEmpty()){
            return null;
        }
        return queue.poll();
    }
    public String getPair(){
        return pairID;
    }
}

sealed interface Message
    permits Message1,Message2 {}

record Message1(
        int senderID,
        int receiverID,
        String pairID,
        MessageType type,
        String text
) implements Message {}
record Message2(
        int senderID,
        int receiverID,
        String pairID,
        MessageType type,
        String text
) implements Message {}

record MessageEnvelope(
        int version,
        int classMessage,
        JsonElement message
) {
}
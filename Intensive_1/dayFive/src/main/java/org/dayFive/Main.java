package org.dayFive;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.concurrent.*;

public class Main {
        static void main() throws InterruptedException {
            MessageRecipient recipient = new MessageRecipient();
            ExecutorService senders = Executors.newFixedThreadPool(4);
            for (int i = 0; i < 4; i++) {
                final int id = i;
                senders.submit(() -> {
                    for (int j = 0; j < 5; j++) {
                        try {
                            MessageEnvelope msgEnvJsonTree = new MessageEnvelope(2,
                                    new Gson().toJsonTree(new Message(id*10+j,"Сообщение от потока "+id)));
                            String msg = new Gson().toJson(msgEnvJsonTree);
                            recipient.send(msg);
                            Thread.sleep(10);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                });
            }
            senders.shutdown();
            senders.awaitTermination(1, TimeUnit.SECONDS);
            Thread.sleep(100);
            recipient.shutdown();
        }
    }

     class MessageRecipient {
        private final ArrayBlockingQueue<String> queue = new ArrayBlockingQueue<>(1000);
        private final ExecutorService executorService = Executors.newSingleThreadExecutor();
        public MessageRecipient(){
            executorService.submit(this::consume);//один поток с очередью на прием сообщений
        }
        public void send(String json) throws InterruptedException {//отправить сообщение
            queue.put(json);//кладу сообщения в очередь, блокируется, если очередь полная
        }
        private void consume() {//принять сообщение
            try {
                while (!Thread.currentThread().isInterrupted()){
                    Gson gson = new Gson();
                    MessageEnvelope msg = gson.fromJson(queue.take(),MessageEnvelope.class);//ждет, когда появится
                    // сообщение, достает из очереди
                    switch (msg.version()){
                        case 1 -> handleV1(new Gson().fromJson(msg.element(),Message.class));
                        case 2 -> handleV2(new Gson().fromJson(msg.element(),Message.class));
                        default -> throw new Exception("Неизвестная версия сообщения");
                    }
                }
            } catch(InterruptedException e){
                Thread.currentThread().interrupt();
            } catch(Exception e){
                System.out.println(e);
            }
        }
        private void handleV1(Message message){
            System.out.println("Получено сообщение: "+message.text());
        }
        private void handleV2(Message message){
            System.out.println("Сообщение нового образца: "+message.text());
        }
        public void shutdown() {
            executorService.shutdownNow();
        }
    }
    record Message(
            int ID,
            String text
    ){}
    record MessageEnvelope(
            int version,
            JsonElement element
    ){}


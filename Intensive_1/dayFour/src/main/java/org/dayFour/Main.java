package org.dayFour;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonSyntaxException;
import java.util.HashMap;
import java.util.Map;

public class Main {
    static void main() {
        Room room = new Room("room");
        room.addUser(new User(1,"Layla"));
        room.addUser(new User(2,"Anna"));
        room.addUser(new User(3,"Alice"));

        try {
            //String newJson = send("text",room,room.getUser(1));
            JsonElement jsonElement = new Gson().toJsonTree("text");
            MessageEnvelope env = new MessageEnvelope(1,jsonElement);
            String newJson = new Gson().toJson(env);//будет ошибка невалидный handle
            try {
                receive(newJson);
            } catch (Exception e) {
                System.out.println(e.getMessage());
            }
        } catch (Exception ex) {
            System.out.println("Ошибка отправки:"+ex.getMessage());
        }
    }

    static String send(String message,Room room,User user) throws Exception {
        if (message == null || message.isEmpty()) {
            throw new Exception("Отсутствует текст сообщения");
        }
        if (user == null) {
            throw new Exception("Не введен пользователь");
        }
        if (room.isUser(user.getId())){
            Gson gson = new Gson();
            MessageChat1 newMessage = new MessageChat1(room,user,MessageType.CHAT,message);
            JsonElement jsonElement = gson.toJsonTree(newMessage);
            MessageEnvelope env = new MessageEnvelope(1,jsonElement);
            return gson.toJson(env);
        } else {
            throw new Exception("Пользователя не существует");
        }
    }
    static void receive(String json) throws Exception {
        Gson gson = new Gson();
        MessageEnvelope env = null;
        try {
            env = gson.fromJson(json, MessageEnvelope.class);
        } catch (JsonSyntaxException e) {
            throw new JsonSyntaxException("Невалидный json. Уровень env");
        }
        switch (env.version()) {
                case 1 -> {
                    try {
                        handleV1(gson.fromJson(env.payload(), MessageChat1.class));
                    } catch (JsonSyntaxException e) {
                        throw new JsonSyntaxException("Невалидный json. Уровень handle");
                    }
                }
                case 2 -> {
                    try {
                        handleV2(gson.fromJson(env.payload(), MessageChat2.class));
                    } catch (JsonSyntaxException e) {
                        throw new JsonSyntaxException("Невалидный json. Уровень handle");
                    }
                }
                default -> throw new Exception("Неизвестная версия");
            }
    }
    private static void handleV1(MessageChat1 msg) {
            System.out.println("Пришло сообщение старого типа: " + msg.message() + " в чате " +
                    msg.room() + " от пользователя: " + msg.user().toString());
    }
    private static void handleV2(MessageChat2 msg) {
        System.out.println("Пришло сообщение нового типа: " + msg.message() + " в чате " +
                msg.room() + " от пользователя: " + msg.user().toString()+
                ". Дополнительная информация: "+msg.message2());
    }
}
class User {
    private final int id;
    private String name;
    public User(int id, String name) {
        this.id = id;
        this.name = name;
    }
    public int getId() {
        return id;
    }
    @Override
    public String toString() {
        return name;
    }
}

enum MessageType{
    CHAT,
    SYSTEM,
    UNKNOWN
}

class Room{
    private String name;
    private final Map<Integer,User> users = new HashMap<>();
    public Room(String name){
        this.name = name;
    }
    public boolean isUser(int id){
        return users.get(id) != null;
    }
    public void addUser(User user){
        users.put(user.getId(), user);
    }
    public void removeUser(int id){
        users.remove(id);
    }
    public User getUser(int id){
        return users.get(id);
    }
    @Override
    public String toString() {
        return name;
    }
}
record MessageChat1(
        Room room,
        User user,
        MessageType type,
        String message
){}
record MessageChat2(
        Room room,
        User user,
        MessageType type,
        String message,
        String message2
){}
record MessageEnvelope(
        int version,
        JsonElement payload
){}
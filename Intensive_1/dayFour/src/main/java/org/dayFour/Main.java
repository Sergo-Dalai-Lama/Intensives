package org.dayFour;

import com.google.gson.JsonElement;

import java.util.ArrayList;
import java.util.List;

public class Main {
    static void main() {
        Room room = new Room();
        for (int i = 1;i<10;i++) {
            User user;
            if (i<5) {
                 user = new User(i, "Alice");
            } else {
                 user = new User(i, "Layla");
            }
            room.addUser(user);
        }

    }
}
class User {
    private final int id;
    private String name;

    public User(int id, String name) {
        this.id = id;
    }

    public int getId() {
        return id;
    }
}

enum MessageType{
    CHAT,
    SYSTEM,
    UNKNOWN
}

class Room{
    private final List<User> users = new ArrayList<>();
    public boolean isUser(int id){
        return users.stream().anyMatch(u -> u.getId() == id);
    }
    public void addUser(User user){
        users.add(user);
    }
    public void removeUser(User user){
        users.remove(user);
    }
}
record MessageChat(
        Room room,
        User user,
        MessageType type,
        String message
){}
record MessageEnvelope(
        int version,
        JsonElement payload
){}
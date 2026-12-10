# Темы и цели шестого дня интенсива. Результаты их выполнения

Реализовать полный цикл "многопоточная запись сообщений - многопоточный вывод сообщений" с 
json сериализацией-десериализацией

# СХЕМА ПОЛНОГО ЦИКЛА

```mermaid
flowchart TD
    subgraph Users["Три пользователя (3 потока)"]
        U1[User1 Thread]
        U2[User2 Thread]
        U3[User3 Thread]
    end

    U1 -->|generate 2 msgs| M1[Message objects]
    U2 -->|generate 2 msgs| M2[Message objects]
    U3 -->|generate 2 msgs| M3[Message objects]

    M1 --> JE1[toJsonElement + set version]
    M2 --> JE2[toJsonElement + set version]
    M3 --> JE3[toJsonElement + set version]

    JE1 --> JT1[toJsonTree]
    JE2 --> JT2[toJsonTree]
    JE3 --> JT3[toJsonTree]

    JT1 --> PQ1[BlockingQueue size=2<br/>PairQueue User1]
    JT2 --> PQ2[BlockingQueue size=2<br/>PairQueue User2]
    JT3 --> PQ3[BlockingQueue size=2<br/>PairQueue User3]

    subgraph Network["Имитация сети (пункты 5-6)"]
        NC[NetworkCollector Thread<br/>смотрит заполненные пары]
        BQ[(BigQueue<br/>BlockingQueue всех сообщений)]
        NP[NetworkProcessor Thread<br/>достаёт из BigQueue]
    end

    PQ1 -->|пара заполнена| NC
    PQ2 -->|пара заполнена| NC
    PQ3 -->|пара заполнена| NC

    NC -->|кладёт пару| BQ
    BQ --> NP

    NP -->|fromJson + определить version| VR{VersionRouter}

    subgraph Versions["Потоки по версиям (пункт 7-8)"]
        V1[Version1 Thread]
        V2[Version2 Thread]
        V3[Version3 Thread]
    end

    VR -->|version=1| V1
    VR -->|version=2| V2
    VR -->|version=3| V3

    V1 -->|определить from → положить в pair queue| PQV1[Pair queues по отправителям]
    V2 --> PQV2[Pair queues по отправителям]
    V3 --> PQV3[Pair queues по отправителям]

    PQV1 -->|очередь полная| DH[DeliveryHandler<br/>достать + определить to + открыть]
    PQV2 --> DH
    PQV3 --> DH

    DH -->|доставить| U1
    DH -->|доставить| U2
    DH -->|доставить| U3
```

Во время написания кода выяснено:
1. Нельзя создавать ThreadLocalRandom вне CompletableFuture, так как генератор создается в том же потоке, в котором его
написали.
2. fromJson не умеет парсить интерфейсы и расширенные классы, нужно писать или адаптер или создавать маркер типа.
3. НЕ ЗАБЫВАТЬ ЗАПУСКАТЬ COMPLETABLEFUTURE С ПОМОЩЬЮ JOIN. НЕ ЗАБЫВАТЬ ОСТАНАВЛИВАТЬ ПОТОКИ С ПОМОЩЬЮ SHUTDOWN

Проверял создание сообщений и перемещение их в очередь с помощью этого кода
```java

do {
            Gson gson = new Gson();
            MessageEnvelope messageEnv =  gson.fromJson(bigQueue.poll(),MessageEnvelope.class);
            Message message = null;
            if (messageEnv != null) {
                switch (messageEnv.classMessage()){
                    case 1:
                        try {
                            message = gson.fromJson(messageEnv.message(), Message1.class);
                        } catch (JsonSyntaxException e) {
                            throw new JsonSyntaxException(e);
                        }
                        break;
                    case 2:
                        try {
                            message = gson.fromJson(messageEnv.message(), Message2.class);
                        } catch (JsonSyntaxException e) {
                            throw new JsonSyntaxException(e);
                        }
                }

            }
            if (message!=null) {
                switch (message){
                    case Message1(int senderID, int receiverID,String pairID, MessageType type, String text) -> {
                        System.out.println(text);
                    }
                    case Message2(int senderID, int receiverID,String pairID, MessageType type, String text) ->  {
                        System.out.println(text);
                    }
                }
            }

        } while (!bigQueue.isEmpty());
```
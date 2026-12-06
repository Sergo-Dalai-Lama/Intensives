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
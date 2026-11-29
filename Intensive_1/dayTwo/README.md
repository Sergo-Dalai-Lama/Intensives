# Темы и цели второго дня интенсива. Результаты их выполнения

Теория
1. Race Condition.
2. synchronized.
3. Мониторы объектов и блокировки.
4. volatile.
5. Атомарные операции.
6. AtomicInteger, AtomicLong.
7. ConcurrentHashMap.
8. BlockingQueue.
9. Deadlock.
10. Thread Safety.
11. Видимость изменений между потоками

# 1. Race condition

Проблема - из разных потоков идет чтение и запись одних и тех же данных. Результат зависит от порядка выполнения.
Операции начинают перебивать друг друга и получаем результат не тот, который ожидаем увидеть.
Это называется race condition.

Пример кода
```java
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Main {
    static void main() {
        Counter counter = new Counter();
        ExecutorService executorService = Executors.newFixedThreadPool(10);
        for (int i = 1; i <= 100; i++) {
            executorService.submit(() -> counter.increment());
            executorService.submit(() -> counter.increment());
            executorService.submit(() -> counter.increment());
            executorService.submit(() -> counter.increment());
            executorService.submit(() -> counter.increment());
            executorService.submit(() -> counter.increment());
            executorService.submit(() -> counter.increment());
            executorService.submit(() -> counter.increment());
            executorService.submit(() -> counter.increment());
            executorService.submit(() -> counter.increment());
        }
        executorService.shutdown();
        System.out.println("Ожидаемое значение 1000");
        System.out.println("Реальное значение "+counter.get());
    }
}

class Counter {
private int value = 0;
   void increment() {
      value++;
   }
   public int get() {
       return value;
   }
}
```
Вывод будет такой:
```
Ожидаемое значение 1000
Реальное значение 876
```
value++ - это не одна операция, а три. Чтение → прибавление → запись. Она не атомарна (см п.5).

# 2. synchronized

synchronized - это встроенных механизм взаимного исключения и видимости объекта. Он использует монитор объекта.
Механизм гарантирует что одну критическую операцию выполняет только один поток.
Важные свойства synchronized:
1. Реентрабельность (reentrancy). Один поток, владеющий монитором, может зайти в другие synchronized-блоки или методы,
синхронизированные на том же объекте без взаимной блокировки. Счетчик захватов увеличивается. Освободится поток только
когда счетчик будет равен 0.
2. Видимость (happens-before). Выход из synchronized гарантирует, что все изменения, сделанные внутри блока будут видны 
следующему потоку, который войдет в этот synchronized на том же мониторе. Без этого даже после synchronized другие
потоки могли бы не увидеть изменения.
3. static synchronized. Захватывает монитор объекта класса, а не его экземпляра. Это отличает его от классического 
(instance) synchronized. Монитор блокирует объект класса (MyClass.class) и все его методы имеют один и тот же монитор и
поэтому могут использовать только один поток. static тоже реентрабелен и может внутри себя вызывать другие synchronized
того же класса. static естественный способ защитить статические поля и ресурсы класса. Такой механизм может независимо
блокировать монитор. Один поток принадлежит static synchronized, а другой, вызванный экземпляром класса не блокируют
друг друга, т.к. класс vs экземпляр класса.

Синхронизация может быть на неправильном объекте. Например, синхронизация на объекте this делает класс уязвимым - 
внешний код может захватить монитор и заблокировать synchronized. Синхронизация на объектах, которые могут быть 
интернированы опасна. (Интернированные объекты это такие объекты, которые имеют общую ссылку на одинаковые элементы, 
например String ("hello" помещается в единый String pool), Integer, Boolean). Надо создавать отдельный приватный объект
для монитора.

Синхронизация не делает объект автоматически immutable. Например, если опубликовали ссылку на объект раньше его 
инициализации (через this в конструкторе), то другие методы могут увидеть частично инициализированный объект даже при 
наличии synchronized. 

synchronized тяжелая операция, поэтому если требуется много частых и коротких операций, лучше использовать для этого
atomic или ReentrantLock. 

Поток, ждущий synchronized нельзя прервать (interrupt() не сработает, пока он не захватит замок).

Поправленный код из 1 пункта:
```java
class Counter {
private int value = 0;
   synchronized void increment() {
      value++;
   }
   public synchronized int get() {
       return value;
   }
}
```
Вывод будет уже такой:
```
Ожидаемое значение 1000
Реальное значение 1000
```
Но лучше использовать синхронизацию с отдельным замком:
```java
class Counter {
    private final Object lock = new Object();
    private int value = 0;
    void increment() {
        synchronized (lock) {value++;}
   }
   public int get() {
       return value;
   }
}
```

# 3. Мониторы объектов и блокировки

У каждого объекта есть монитор (lock). synchronized захватывает монитор объекта (или this, или Class у static). Поток,
который не смог захватить монитор ждет (wait set). 
Методы внутри synchronized:
- wait() - поток отпускает монитор и засыпает, пока его не разбудят.
- notify() - будит один случайный поток, ждущий на этом мониторе.
- notifyAll() - будит все потоки на мониторе.

Классический сценарий: один поток ждет условия (например "очередь не пуста"), другой поток это условие выполняет и будит
следующего.
Пример кода с производителем и потребителем:
```java
import java.util.LinkedList;
import java.util.Queue;
public class Main {
    static void main() throws InterruptedException {
        SharedBuffer buffer = new SharedBuffer(5);//создали экземпляр на очередь из 5 значений.
        //producer (производитель)
        Thread producer =  new Thread(() -> {
           try {
                for (int i = 0; i < 15; i++) {
                buffer.put(i);
                Thread.sleep(200);//небольшая задержка для наглядности
                }
           } catch (InterruptedException e) {
               Thread.currentThread().interrupt();
           }
        }, "Producer");
        //consunmer (потребитель)
        Thread consumer =  new Thread(() -> {
            try {
                for (int i = 0; i < 15; i++) {
                    buffer.take();
                    Thread.sleep(500);//немного медленнее, чем производитель
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        },"Consumer");
        producer.start();
        consumer.start();
    }
}

class SharedBuffer {
    private final Queue<Integer> queue =  new LinkedList<>();
    private final int capacity;
    public SharedBuffer(int capacity) {
        this.capacity = capacity;
    }
    public synchronized void put(int value) throws InterruptedException {
        while (queue.size()==capacity){
            System.out.println(Thread.currentThread().getName()+" - очередь полна. Жду...");
            wait();//отпускаем монитор и засыпаем
        }
        queue.add(value);
        System.out.println(Thread.currentThread().getName()+" положил "+value+". Размер очереди "+queue.size());
        notifyAll();//будет все потоки
    }
    public synchronized void take() throws InterruptedException {
        while (queue.isEmpty()){
            System.out.println(Thread.currentThread().getName()+" очередь пуста. Жду ее заполнения");
            wait();
        }
        int value = queue.poll();
        System.out.println(Thread.currentThread().getName()+" взял "+value+". Размер очереди "+queue.size());
        notifyAll();
    }
}
```
Вывод будет такой:
```
...
Producer положил 6. Размер очереди 4
Producer положил 7. Размер очереди 5
Consumer взял 3. Размер очереди 4
Producer положил 8. Размер очереди 5
Producer - очередь полна. Жду...
Consumer взял 4. Размер очереди 4
...
Producer положил 14. Размер очереди 5
Consumer взял 10. Размер очереди 4
Consumer взял 11. Размер очереди 3
Consumer взял 12. Размер очереди 2
Consumer взял 13. Размер очереди 1
Consumer взял 14. Размер очереди 0
```
Что происходит в коде:
- сначала создали экземпляр с размером очереди 5.
- оба потока работают с одним конкретным экземпляром, соответственно с одним и тем же монитором.
- производитель кладет элементы быстрее потребителя и поэтому когда очередь заполняется, поток засыпает.
- на 6-й попытке вызов put засыпает, так как очередь полна и ждет, когда поток разбудят.
- потребитель забирает значение из очереди и вызывает notifyAll - производитель просыпается и поток продолжает работать.
- то же самое происходит и со стороны потребителя, но с учетом опустения очереди. 
Здесь не используется if, так как после пробуждения условие снова может стать ложным (spurious wakeup или другой поток 
успел забрать элемент). Spurious wakeup - это когда элемент пробудился без явного вызова, например из-за технических 
особенностей ОС или JVM. Для защиты от этого надо всегда вызывать wait (или await) внутри цикла while. 
notifiAll безопаснее notify, когда несколько потоков ждут разных условий.

Важные моменты из примера:
- wait() и notifyAll() принадлежат текущему экземпляру (this внутри synchronized-методов).
- после wait() поток снова проверяет условие while, потому что его могли разбудить, но условие стало ложным.
- notifyAll() будит всех ждущих. Если один производитель и один потребитель, то можно использовать notify. 
- пока поток спит (wait), монитор свободен для использования synchronized-методов другими потоками.

Если добавить еще одного потребителя с более быстрым забором из очереди, то вывод будет такой:
```
Producer положил 0. Размер очереди 1
Consumer 1 взял 0. Размер очереди 0
Consumer 2 очередь пуста. Жду ее заполнения
Producer положил 1. Размер очереди 1
...
Producer - очередь полна. Жду...
Consumer 2 взял 9. Размер очереди 4
Producer положил 14. Размер очереди 5
Consumer 2 взял 10. Размер очереди 4
Consumer 1 взял 11. Размер очереди 3
Consumer 2 взял 12. Размер очереди 2
Consumer 1 взял 13. Размер очереди 1
Consumer 1 взял 14. Размер очереди 0
```

# 4. volatile

volatile - это модификатор поля переменной. Он гарантирует видимость изменений с ней и запрещает переупорядочивание 
операций с ней.
Чтение и запись переменной идут через общую память, а не локальный кэш потоков и поэтому изменения в одном потоке видны
всем. При запрете переупорядочивания компилятор запрещает нарушать порядок чтение-запись (правило happens-before)
volatile-переменной. Операции присвоения и чтения выполняются атомарно (см. п. 5).
volatile не делает значение потокобезопасным. Выражения вроде count++ содержат в себе чтение, изменение, запись и при 
одновременном доступе к нему нескольких потоков возможен race condition. ДЛя таких случаев используют synchronized,
lock, atomic.
Пример кода с проблемой:
```java
public class Main {
    private static boolean running = true;
    static void main() throws InterruptedException {
    Thread thread = new Thread(() -> {
        System.out.println("Поток запущен");
        long counter = 0;
       while(running){
           counter++;
       }
       System.out.println("Счетчик остановлен. Счетчик = "+counter);
    });
    thread.start();
    Thread.sleep(1000);
    System.out.println("Главный поток ставит running = false");
    running = false;
    thread.join();
    System.out.println("Главный поток завершен");
    }
}
```
Вывод будет такой:
```
Поток запущен
Главный поток ставит running = false
```
Главный поток меняет значение running, но изменение не доходит до thread, поэтому поток никогда не завершается. Для 
таких моментов используется volatile.
Решение проблемы в виде кода:
```java
private static volatile boolean running = true;
```
Теперь thread увидит изменение другого потока и гарантированно завершится. Тогда вывод будет такой:
```
Поток запущен
Главный поток ставит running = false
Счетчик остановлен. Счетчик = 450480842
Главный поток завершен
```
volatile хорошо использовать для флагов, статусов, ссылок на неизменяемые объекты. Для других вариантов вроде счетчика
лучше использовать atomic иди synchronized.

# 5. Атомарные операции

Атомарная операция выполняется или целиком или не выполняется вообще. Другие потоки не могут увидеть ее промежуточное 
состояние. Решают проблему, когда несколько потоков пытаются записать, читать, изменить объект. Атомарные операции 
используются в данном случае и помогают избежать race condition. Большинство простых операций java не атомарны, 
класс concurreint.atomic* представляет атомарные операции без необходимости блокировок потоков.
Основные классы это: 
- AtomicInteger (класс Integer)
- AtomicLong (класс Long)
- AtomicBoolean (класс Boolean)
- AtomicReference (любой объект)
- AtomicIntegerArray и т.д. (массивы)

# 6. AtomicInteger, AtomicReference

AtomicInteger самый частый случай.

```java
import java.util.concurrent.atomic.AtomicInteger;
public class Main {
    static void main() throws InterruptedException {
        AtomicInteger count = new AtomicInteger(0);
        //атомарный инкремент
        int newValue = count.incrementAndGet();//++count
        int oldValue = count.getAndIncrement();//count++
        //атомарный декремент
        count.decrementAndGet();//--count
        count.getAndDecrement();//count--
        //просто установить/получить
        count.set(100);
        int currentValue = count.get();
        //атомарное сложение
        count.addAndGet(5);
        count.getAndAdd(5);
    }
}
```
Метод updateAndGet/accumulateAndGet:
```java
count.updateAndGet(value -> Math.min(value+1,100));
count.accumulateAndGet(10,(current,update),current+update);
```
AtomicReference<T> - работа с атомарным собственным объектом. Позволяет менять ссылку на объект, а не примитив.

Пример кода с атомарным изменением состояния пользователя.
```java

import java.util.concurrent.atomic.*;
public class Main {
    static void main() throws InterruptedException {
//создаем AtomicReference с начальным состоянием
        AtomicReference<UserState> userRefAnna = new AtomicReference<>(new UserState("Anna",0,0));
        System.out.println("Начальное состояние Anna: "+userRefAnna.get());
        Thread[] threads = new Thread[5];//создали 5 потоков
        for (int i = 0; i < threads.length; i++) {
            final int points = (i+1)*30;
            //атомарное обновление через updateAndGet
                threads[i] = new Thread(() -> {
                userRefAnna.updateAndGet(currentState ->{
                    System.out.println(Thread.currentThread().getName()+" видит "+currentState);
                    return currentState.addScore(points);
                });
                },"Thread "+i);
                threads[i].start();
        }
        //ждем завершения всех потоков
        for (Thread thread : threads) {
            thread.join();
        }
        //смотрим финальный результат
        System.out.println("\nФинальное состояние: "+userRefAnna.get());
    }
}
class UserState {
    //неизменяемый класс состояния
    final String name;
    final int score;
    final int level;
    public UserState(String name, int score, int level) {
        this.name = name;
        this.score = score;
        this.level = level;
    }
    UserState addScore(int points) {
        int newScore = points + this.score;
        int newLevel = newScore/100;//каждые 100 очков новый уровень
        return new UserState(name, newScore, newLevel);//вернули новый экземпляр класса
    }
    @Override
    public String toString() {
        return "UserState [name=" + name + ", score=" + score + ", level=" + level + "]";
    }
}
```
Вывод программы:
```
Начальное состояние Anna: UserState [name=Anna, score=0, level=0]
Thread 0 видит UserState [name=Anna, score=0, level=0]
Thread 4 видит UserState [name=Anna, score=0, level=0]
Thread 1 видит UserState [name=Anna, score=0, level=0]
Thread 2 видит UserState [name=Anna, score=0, level=0]
Thread 3 видит UserState [name=Anna, score=0, level=0]
Thread 0 видит UserState [name=Anna, score=90, level=0]
Thread 1 видит UserState [name=Anna, score=90, level=0]
Thread 3 видит UserState [name=Anna, score=90, level=0]
Thread 4 видит UserState [name=Anna, score=90, level=0]
Thread 1 видит UserState [name=Anna, score=120, level=1]
Thread 3 видит UserState [name=Anna, score=120, level=1]
Thread 4 видит UserState [name=Anna, score=120, level=1]
Thread 3 видит UserState [name=Anna, score=180, level=1]
Thread 4 видит UserState [name=Anna, score=180, level=1]
Thread 4 видит UserState [name=Anna, score=300, level=3]

Финальное состояние: UserState [name=Anna, score=450, level=4]
```
Внутри updateAndGet примерно такой цикл:
```java
do {
    prev = get();//прочитали текущее состояние
    next = updateFunction.apply(prev);//вычислили новое
    } while (!compareAndSet(prev,next))//попытались изменить состояние
```
- то есть метод сам повторяет попытку, если кто-то успел изменить состояние. Когда видим один и тот же вывод у разных
потоков:
```
Thread 0 ...  score=0
Thread 4 ...  score=0
Thread 1 ...  score=0
```
- это означает, что потоки успели прочитать состояние, вычислили новое, но compareAndSet() позволил изменить его только
у одного. Остальные пошли на следующую итерацию цикла.
```
Thread 0 ... score=90
Thread 1 ... score=90
```
- Дальше видим изменившееся значение - кто-то успел поменять его и остальные уже вычисляют новое значение относительно
этого состояния. Так продолжается пока все обновления не примутся. Поэтому финальный score=450 это не "спокойно меняют
состояние один за другим", а постоянная попытка всех сразу считать состояние, изменить его, записать. Но записать сразу
может только один поток.

Атомарность гарантирует, что ни один поток не потеряется и все обновления гарантированно будут применены.

# 7. ConcurrentHashMap

ConcurrentHashMap позволяет высокую степень параллелизма, так как не блокирует состояние. Имеет методы compute,
merge. computeIfAbsent. Они удобны и потокобезопасны. Производят чтение, изменение и запись атомарно. Без них пришлось
бы писать synchronize или putIfAbsent + проверки, которые все равно могли бы не исключать гонки. Полезно для работы с
одной картой, которая может использоваться в нескольких потоках.
- computeIfAbsent - вычисляет значение, когда ключа еще нет. Ленивая инициализация коллекций без гонки.
- compute - всегда пересчитывает значение, даже если ключа не было.
- merge - удобен для счетчиков и аккумуляции.
```java
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class Main {
    static void main() throws InterruptedException {
        ConcurrentHashMap<String,Integer> scores = new ConcurrentHashMap<>();
        ConcurrentHashMap<String, List<String>> userActions = new ConcurrentHashMap<>();
        //применение computeIfAbsent - когда ключа еще нет.
        System.out.println("==ComputeIfAbsent==");
        //несколько потоков могут одновременно запросить список пользователей
        Runnable runnable = () -> {
            List<String> actions = userActions.computeIfAbsent("Alice", k -> {
                        System.out.println(Thread.currentThread().getName()+" создает новый список для "+k);
                        return new ArrayList<>();
                    }
            );
            //после получения списка можно безопасно добавлять (но сам список не потокобезопасен!)
            synchronized (actions) {
                actions.add("login from "+Thread.currentThread().getName());
            }
        };
        Thread thread1 = new Thread(runnable, "Thread1");
        Thread thread2 = new Thread(runnable, "Thread2");
        Thread thread3 = new Thread(runnable, "Thread3");
        thread1.start();
        thread2.start();
        thread3.start();
        thread1.join();
        thread2.join();
        thread3.join();
        System.out.println("Действия Alice: "+userActions.get("Alice"));
        System.out.println();
    }
}
```
Вывод примерно такой будет (каждый раз меняется, но суть остается та же)
```
==ComputeIfAbsent==
Thread3 создает новый список для Alice
Действия Alice: [login from Thread3, login from Thread1, login from Thread2]
```
Когда один из потоков успевает захватить монитор и назначить ему ключ - другие потоки уже не могут применить 
computeIfAbsent, так как ключ создан Thread3.

```java
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public class Main {
    static void main() throws InterruptedException {
        ConcurrentHashMap<String,Integer> scores = new ConcurrentHashMap<>();
        ConcurrentHashMap<String, List<String>> userActions = new ConcurrentHashMap<>();
        //применение merge - когда ключа нет кладет значение
        //если ключ есть, то применяет функцию слияния
        System.out.println("==merge==");
        //несколько потоков добавляют значения разным игрокам
        Thread[] scorers = new Thread[6];
        String[] players = {"Alice","Layla","Bob","Alice","Mike","Layla"};
        int[] points = {10,20,35,50,15,5};
        for (int i = 0; i < scorers.length; i++) {
            final String player = players[i];
            final int point = points[i];
            scorers[i] = new Thread(() -> {
               scores.merge(player, point, Integer::sum);
               System.out.println(Thread.currentThread().getName()+" добавил "+point+" очков игроку "+player);
            },"Scorer "+i);
            scorers[i].start();
        }
        for (Thread scorer : scorers) {
            scorer.join();
        }
        System.out.println("Итоговое значение очков: "+scores);
        System.out.println();
    }
}
```
Вывод ля функции merge такой:
```
==merge==
Scorer 0 добавил 10 очков игроку Alice
Scorer 1 добавил 20 очков игроку Layla
Scorer 2 добавил 35 очков игроку Bob
Scorer 3 добавил 50 очков игроку Alice
Scorer 4 добавил 15 очков игроку Mike
Scorer 5 добавил 5 очков игроку Layla
Итоговое значение очков: {Mike=15, Bob=35, Layla=25, Alice=60}
```
Если ключ одинаковый (например Alice и Layla), то значения складываются. Если я хочу иметь свое слияние, то я его могу
создать отдельно для своего объекта. Третий аргумент merge это любая функция слияния с сигнатурой 
BiFunction<? super V, ? super V, ? extends V>, то есть метод, который принимает старое значение, новое значение и 
возвращает результат. Например
```java
import java.util.concurrent.ConcurrentHashMap;

public class Main {
    static void main() throws InterruptedException {
ConcurrentHashMap<String,PlayerStats> map = new ConcurrentHashMap<>();
//способ 1: method reference (если метод принимает один аргумент - другое значение)
        map.merge("Alice",new PlayerStats("Alice",10,1),PlayerStats::mergeValue);
//более гибкий способ через лямбду
        map.merge("Alice",new PlayerStats("Alice",20,2),
                (oldStats,newStats)->oldStats.mergeValue(newStats));
        System.out.println(map);
    }
}
class PlayerStats{
private final String name;
private final int score;
private final int kills;
public PlayerStats(String name, int score, int kills) {
    this.name = name;
    this.score = score;
    this.kills = kills;
}
//свой метод слияния
    public PlayerStats mergeValue(PlayerStats other) {
    return new PlayerStats(
            this.name,
            this.score+other.score,
            this.kills+1
    );
    }
@Override
    public String toString() {
    return name + " [score=" + score + " kills=" + kills+"]";
}
}
``` 
С выводом на экран
```
{Alice=Alice [score=30 kills=2]}
```
Важные замечания:
- метод, на который я ссылаюсь должен принимать два значения типа V.
- PlayerStats::mergeValue работает потому что mergeValue - метод экземпляра класса, который принимает один аргумент
  (other). Method reference подставляет текущий объект как первый аргумент.
- объект лучше делать неизменяемым как в примере, чтобы избежать гонки и не было проблем с видимостью.

# 8. BlockingQueue

BlockingQueue - очередь, которая сама блокирует поток, если невозможно выполнить операцию. 
- put(e)/offer(e,timeout) - блокируется, если очередь полна.
- take()/poll(timeout) - Блокируется, если очередь пуста.

Это избавляет от использования wait-notify. Лучше всего подходит для producer-consumer. Реализуется в различном виде,
например, ArrayBlockingQueue<>(), Linked..., Priority....
ArrayBlockingQueue<>() - очередь с фиксированной длиной. Один замок на всю очередь.
Используется когда ограниченный буфер известного размера или когда требуется предсказуемая память.
LinkedBlockingQueue<>() - очередь с неограниченной длиной или с большим лимитом. Два разных замка (на put и take).
Нужен, когда размеры неизвестны или может сильно расти.
PriorityBlockingQueue<>() - неограниченного размера. Объекты помещаются по приоритету, а не в порядке очереди
queue.put(new Task("низкий",10));
queue.put(new Task("высокий",1));
Чем меньше значение - тем выше приоритет.
Task next = queue.take() - сначала покажет "высокий".
SynchronousQueue - очередь без внутреннего хранилища. По сути передает очередь "из рук в руки". После положенного 1
элемента блокируется, пока кто-то не возьмет этот объект. Использовать, когда требует передать задачу строго одному 
потоку-исполнителю (как в Executors.newCashedThreadPool())

Краткое сравнение

| Очередь               | Размер                   | Порядок         | Особенности                           | Типичное применение     |
|-----------------------|--------------------------|-----------------|---------------------------------------|-------------------------|
| ArrayBlockingQueue    | фикс                     | FIFO            | Один замок, экономит память           | Ограниченный буфер      |
| LinkedBlockingQueue   | неограниченный или лимит | FIFO            | Два замка, хорошая производительность | Общая очередь задач     |
| PriorityBlockingQueue | неограниченный           | По приоритету   | Не FIFO                               | Приоритетные задачи     |
| SynchronousQueue      | 0                        | Прямая передача | Нет хранения                          | Передача между потоками |

# 9. Deadlock

DeadLock - когда два потока взаимно ждут друг друга и в итоге ни один из потоков не начинает действовать. Классический
пример - взаимозависимые ключи:
```java
Object lock1 = new Object();
Object lock2 = new Object();
synchronized (lock1) {
    synchronized (lock2){}
        }
        synchronized (lock2){
    synchronized (lock1){} //deadlock
        }
```
Правила избежания deadlock:
- всегда захватывать замки в одном и том же порядке.
- использовать tryLock с таймаутом (ReentrantLock).
- минимизировать вложенность synchronized.

# 10. Thread Safety

Общее понятие - Thread Safety. Класс считается thread-safety, если его методы можно безопасно вызывать без внешней
синхронизации в нескольких потоках. Существует несколько уровней потокобезопасности кода:
- Immutable (самый безопасный).
- Thread-safety (внутренне синхронизирован).
- Conditionally thread-safety (Документировано как синхронизировать)
- Non thread-safety (не потокобезопасен).

Примеры thread-safety классов: String, AtomicInteger, ConcurrentHashMap, CopyOnWriteArrayList

# 11. Видимость изменений между потоками

Без специальных механизмов (volatile, synchronised, atomic*, Lock, final и т.д.) запись в одном потоке может быть не
видна в другом. Гарантии видимости дают:
- выход из synchronized - вход в synchronized на том же мониторе (happens-before).
- запись volatile - чтение того же volatile.
- завершение потока (join).
- запуск потока (start).
- операции с concurrent-коллекциями и atomic-классами.

# Задача
Симулятор банковских переводов с несколькими счетами.
Требования:

1. Есть Account с балансом (AtomicLong или long + synchronized). 
2. Есть пул счетов (ConcurrentHashMap<Long, Account>). 
3. Потоки-переводители (Runnable / Callable) делают переводы между случайными счетами. 
4. Перевод должен быть атомарным относительно двух счетов (нельзя просто два отдельных synchronized — возможен deadlock). 
5. Решение: захватывать мониторы в порядке id счетов или использовать ReentrantLock + tryLock. 
6. Есть «аудитор» (отдельный поток), который периодически проверяет общую сумму всех счетов. Она должна оставаться 
константной (деньги не пропадают и не появляются). 
7. Используй BlockingQueue для очереди задач на перевод (producer кладёт задачи, несколько consumer’ов их выполняют). 
8. Часть переводов запускай через ExecutorService + Future / Callable и собирай результаты (успех/неудача). 
9. Используй volatile флаг для корректной остановки всех потоков. 
10. Добавь возможность безопасного добавления новых счетов из другого потока. 
11. Обработай ситуацию, когда перевод невозможен (недостаточно средств) — без потери консистентности. 
12. В конце выведи статистику: сколько успешных переводов, сколько отказов, финальная сумма.


Цель задачи:

Почувствовать на практике race condition (если убрать синхронизацию), deadlock (если неправильный порядок блокировок), 
проблемы видимости, преимущества concurrent-коллекций и atomic-классов, удобство BlockingQueue + ExecutorService.

# Проблемы при решении задачи

Вот такой код не работает и имеет много ошибок:
```java
public class Main {
    private static volatile boolean running = true;
    private static final ConcurrentHashMap<Long,Account> map = new ConcurrentHashMap<>();//пул счетов
    private static final ExecutorService executorTransfer = Executors.newCachedThreadPool();
    static void main() throws InterruptedException {
        Thread thread = new Thread(() -> {//через 1000 мс остановить работу кода
            try {
                Thread.sleep(1000);
                running = false;
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        });
        thread.start();
        System.out.println("Старт программы");
        for (int i = 1; i <= 100; i++) {
            Account account = new Account(i);
            account.addBalance(ThreadLocalRandom.current().nextInt(1000));
            map.put(account.getId(), account);
        }
    TaskTransfer taskTransfer = new TaskTransfer(7);//создали экземпляр на очередь из макс 7 значений
        //производитель переводов (отдельный поток кладет переводы в очередь)
        while(running) {
            ExecutorService executorProducer = Executors.newSingleThreadExecutor();
            executorProducer.submit(()-> {
                try {
                    taskTransfer.addTask(transferCallable());
                    Thread.sleep(20);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }, "Producer");
            executorProducer.shutdown();
        }
        //потребители переводов (два потока вытаскивают переводы из очереди)
        ExecutorService executorConsumer = Executors.newFixedThreadPool(2);
        while (running) {
            for (int i = 0; i < 2; i++) {
                executorConsumer.submit(()-> {
                    try {
                        Callable<Boolean> resultCallable = taskTransfer.takeTask();
                        makeTransfer(resultCallable);
                        Thread.sleep(35);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }, "Consumer");
            }
        }
        executorConsumer.shutdown();
        thread.join();
        System.out.println("Останов программы");
    }
    static void makeTransfer(Callable<Boolean> callable) {//уже делает перевод
      try {
          Future<Boolean> resultFuture = executorTransfer.submit(callable);
          boolean result = resultFuture.get();
          System.out.println("Результат перевода "+result);
      } catch (Exception e) {
          System.out.println("Ошибка перевода");
      } finally {
          executorTransfer.shutdown();
      }

    }
    static Callable<Boolean> transferCallable() {//возвращает возможный перевод, но еще не переведено
        return () -> {
            long amount = ThreadLocalRandom.current().nextInt(0,1000);
            long fromAccountId = ThreadLocalRandom.current().nextInt(map.size());
            long toAccountId;
            do {
                toAccountId = ThreadLocalRandom.current().nextInt(map.size());
            } while (fromAccountId==toAccountId);
            return transfer(map.get(fromAccountId),map.get(toAccountId),amount);
        };//это callable
    }

   static boolean transfer(Account from, Account to, long amount) {
        Account first = from.getId() < to.getId() ? from : to;//если from меньше to, присвоить first значение from,
        // если нет, то присвоить значение to
        Account second = to.getId() < from.getId() ? to : from;//если to меньше from, присвоить значение to,
        //иначе присвоить значение from
        synchronized (first) {
            synchronized (second) {
                if (from.getBalance() < amount) {
                    return false;//ничего не меняем
                }
                from.addBalance(-amount);
                to.addBalance(amount);
                return true;
            }
        }
    }
}
class TaskTransfer {
    private final BlockingQueue<Callable<Boolean>> blockingQueue = new ArrayBlockingQueue<>(10);//создали очередь из 10
    //будущих переводов
    private final int capacity;//размер очереди на одновременные переводы
    TaskTransfer(int capacity) {
        this.capacity = capacity;
    }

    public synchronized void addTask(Callable<Boolean> task) throws InterruptedException {//положили перевод в очередь
        while (blockingQueue.size() == capacity) {//очередь заполнена. Перевести нельзя сейчас
           System.out.println("Очередь полна");
            wait();
        }
        blockingQueue.add(task);
        notifyAll();
    }
    public synchronized Callable<Boolean> takeTask() throws InterruptedException {//забрали перевод из очереди
        while (blockingQueue.isEmpty()) {//очередь пуста, взять перевести сейчас нельзя
            System.out.println("Очередь пуста");
            wait();
        }
        Callable<Boolean> task = blockingQueue.poll();
        notifyAll();
        return task;
    }
}

class Account {//класс аккаунт
    private final long id;
    private final AtomicLong balance = new AtomicLong(0);//атомарный баланс
    public Account(long id) {
        this.id = id;
    }
    void addBalance(long amount) {//измененное значение баланса
        balance.updateAndGet(balance -> balance + amount);
    }

    long getBalance() {
        return balance.get();
    }
    long getId() {
        return id;
    }
@Override
    public String toString() {
        return "id "+this.id+", balance "+this.balance.get();
    }
}
```

Первая большая ошибка - бесконечное создание задач и неправильное завершение execute'ов:
```java
while(running) {
    ExecutorService executorProducer = Executors.newSingleThreadExecutor(); // новый пул на каждой итерации
    executorProducer.submit(...);
    executorProducer.shutdown(); // shutdown сразу после submit — плохо
}
```
То же самое с consomer'ами. После running=false, циклы выходят, но:
- уже запущенные задачи продолжают работать
- пулы не ждут завершения задач
- нет awaitTermination

Критическая ошибка в makeTransfer - я делаю finally {execute.shutdow} - пул закрывается после первого же перевода. Все
последующие submit будут падать. 

Неправильные id счетов: 1..100, но рандомайзер ищет 0,99.

Лишние Synchronized + wait/notify в BlockingQueue. Очереди самостоятельно могут ждать и завершаться, это лишнее.

Ошибки поправлены, но задача выполнена на 85%. Работает, корректно завершает работу.
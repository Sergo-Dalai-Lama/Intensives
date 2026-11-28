# Темы и цели первого дня интенсива. Результаты их выполнения

1. Разница между процессом, потоком, задачей.
2. Разница между параллелизмом и конкурентностью.
3. Thread, Runnable, Callable.
4. start() и run().
5. Executor и ExecutorService.
6. newFixedThreadPool().
7. newSingleThreadExecutor().
8. newCachedThreadPool().
9. submit и execute().
10. Future, get(),isDone(), cancel().
11. shutdown(), shutdownNow(), awaitTermination().

## 1.
Процесс - это независимая программа со своими ресурсами, выделенной памятью ОС. Запуск java MyApp запускает процесс.
Поток (Thread) - легковесная единица выполнения внутри процесса. Потоки одного процесса разделяют память (health,
static-поля), но имеют свой стек.
Задача (Task) - единица работы, которую нужно выполнить. Обычно представлена Runnable или Callable. Может быть выдана
одному потоку или пулу потоков.
Процесс может содержать много потоков. Поток выполняет задачи. Задача это просто код, который надо выполнить.

## 2.
Конкурентность (Concurrency) - несколько задач продвигаются равномерно на одном потоке по очереди. С точки зрения
наблюдателя они продвигаются одновременно.
Параллелизм - задачи действительно выполняются одновременно (на разных ядрах процессора).

## 3.
Thread - класс, представляющий поток.
Runnable - функциональный интерфейс с методом void run(). Не бросает исключений, не возвращает значений. Удобен, когда
стоит простая задача "выполни это".
Callable - функциональный интерфейс с методом V call() throws Exception. Бросает исключения и возвращает значение.
Удобен, когда требуется задача с получением результата.

## 4.
thread.start() - создает новый поток ОС/JVM и вызывает run() в новом потоке.
thread.run() - просто вызывает метод run() в текущем потоке. Нового потока при этом не создается.

Если выполнить такой код
```java
public class Main {
    static void main() {
Thread r =  new Thread(() -> System.out.println("Новый поток внутри задачи: "+Thread.currentThread().getName()));
System.out.println("До start() выполняется в текущем потоке: "+Thread.currentThread().getName());
r.start();
    }
}
```
...то вывод будет такой
```
До start() выполняется в текущем потоке: main
Новый поток внутри задачи: Thread-0
```
Сначала выполняется main - то, что вне созданного потока r, а потом запускается поток r.
Если же добавить к r.start() еще r.run(), то вывод изменится
```
До start() выполняется в текущем потоке: main
Новый поток внутри задачи: main
Новый поток внутри задачи: Thread-0
```
Как видно, start() создал отдельный поток для выполнения, а run работал в потоке main.

## 5.
Executor - интерфейс с одним методом executor(Runnable). Отделяет "что делать" от "как и где выполнить".
ExecutorService расширяет Executor и позволяет контролировать поток. Позволяет управлять жизненным циклом (например
shutdown, submit и т.д.) и работой Callable.
Рекомендуется использовать Executor, а не создавать потоки Thread вручную.

## 6.
newFixedThreadPool(n) - создает фиксированное количество потоков n. Если задач больше, чем потоков, то они встают в
очередь.
Пример кода с двумя потоками и 10 задачами
```java
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
public class Main {
    static void main() {
        ExecutorService pool = Executors.newFixedThreadPool(2);// создали два потока
        for (int i = 1; i <= 10; i++) {
            final int  taskID = i;
            pool.execute(() -> {
                System.out.println("Задача "+taskID+" выполняется в потоке "+Thread.currentThread().getName());
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {}
            });
        }
    pool.shutdown();//см пункт 11.
    }
}
```
Вывод кода будет такой:
```
Задача 1 выполняется в потоке pool-1-thread-1
Задача 2 выполняется в потоке pool-1-thread-2
Задача 4 выполняется в потоке pool-1-thread-2
Задача 3 выполняется в потоке pool-1-thread-1
Задача 5 выполняется в потоке pool-1-thread-2
Задача 6 выполняется в потоке pool-1-thread-1
Задача 8 выполняется в потоке pool-1-thread-1
Задача 7 выполняется в потоке pool-1-thread-2
Задача 9 выполняется в потоке pool-1-thread-1
Задача 10 выполняется в потоке pool-1-thread-2
```
Видно, что задачи выполняются не по порядку их создания, потоки так же распределяются не по порядку. Как только поток в
пуле освободился - его занимает свободная задача. Остальные ждут. Сначала выполнились задачи 1 и 2 в потоках 1 и 2
соответственно. Потом выполнились задачи 4 и 3 в потоках 2 и 1 и т.д.

## 7.
newSingleThreadExecutor() - метод позволяет запускать пул с одним потоком. Задачи выполняются строго последовательно.
Удобно, когда нужно решать задачу и избегать гонки за ресурсы.
```java
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
public class Main {
    static void main() {
        ExecutorService single = Executors.newSingleThreadExecutor();
        single.execute(() -> System.out.println("Первая задача"));
        single.execute(() -> System.out.println("Вторая задача"));//выполнится после первой
    single.shutdown();//см пункт 11.
    }
}
```
Вывод будет такой:
```
Первая задача
Вторая задача
```

## 8.
newCachedThreadPool() - создает динамическй пул, который увеличивает количество потоков при увеличении числа задач.
Долго простаивающие потоки удаляются.

```java
import java.util.concurrent.ExecutorService;
ExecutorService cached = Executors.newCachedThreadPool();
```
Такой код создает пул и ожидает приход задач. На каждую задачу создает отдельный поток.

## 9.
submit() и execute().
execute() - метод из интерфейса Execute. Не возвращает результат, не имеет Future (см п.10).
submit() - метод из интерфейса ExecuteService. Может возвращать результат, ловить исключения. Есть перегрузки для
Runnable и Callable. Возвращает Future.
Пример кода
```java
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
public class Main {
    static void main() throws ExecutionException, InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(1);
        pool.execute(() ->System.out.println("Без результата - execute"));
        Future<?> f1 = pool.submit(() -> System.out.println("Запущен submit Runnable"));//Runnable
        Future<Integer> f2 = pool.submit(() -> 42);//Callable
        System.out.println(f2.get());
    pool.shutdown();//см пункт 11.
    }
}
```
Вывод будет такой:
```
Без результата - execute
Запущен submit Runnable
42
```
Когда выполняем execute, то задача выполняется и мы не можем управлять ее жизненным циклом, не можем получить результат.
Когда выполняем submit, то можем перегрузить его. Как в примере выше.
Разница между Callable и Runnable представлена ниже

||f1 (Runnable)|f2 (Callable)|
|-|-|-|
|Что возвращает задача|Ничего (void)|Значение типа (Integer)|
|Тип Future|<?>|<Integer>|
|Что возвращает get()|null|42|
|Основная цель|Просто запустить задачу и при желании дождаться ее окончания|Запустить задачу и получить результат асинхронной работы |
submit перегружен:
Future<?> - Runnable
Future<T> - Callable.

Как достать "42"? Через get().
f2.get() - ждет бесконечно.
f2.get(1,TimeUnit.SECONDS) - ждет 1 секунду.
Можно сначала проверить f2.isDone() и только потом вызвать f2.get().
В f1.get() всегда null. Результат тут нужен только для того, чтобы дождаться завершения задачи.

## 10.
Future<T> представляет результат асинхронной задачи.
-get() - блокирует текущий поток пока результат не будет готов или не выбросит исключение.
-isDone() - если true, то задача завершилась (успешно, с ошибкой или отменена).
-cancel(boolean mayInterruptIfRunning) - пытается отменить задачу. Если true и задача еще в процессе,
то поток можно прервать.
Пример кода
```java
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
public class Main {
    static void main() throws ExecutionException, InterruptedException {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        Future<String> future = pool.submit(() -> {
                    Thread.sleep(2000);
                    return "Задача выполнена";}
        );
        System.out.println("Пробуем сразу isDone: " + future.isDone());//false
        String result = future.get();//блокируется дальше до получения результата
        System.out.println(result);
        System.out.println("Пробуем isDone после получения результата: " + future.isDone());//true
    pool.shutdown();//см пункт 11.
    }
}
```
Вывод будет такой
```
Пробуем сразу isDone: false
Задача выполнена
Пробуем isDone после получения результата: true
```
cancel() не убивает задачу и не удаляет поток. Он отменяет стоящие в очереди к данному Future задачи.
Когда cancel() возвращает true и когда false:

|Состояние задачи|cancel(true)|cancel(false)|
|-|-|-|
|Еще не началось выполнение (в очереди)|true - задача будет убрана из очереди|true - задачу уберут из очереди|
|Задача уже начала свое выполнение|true - задачу дают завершить через interrupt()|false - задаче дают доработать|
|Уже завершилась (успешно, с ошибкой или отменена)|false|false|

То есть true означает "отмена прошла, задача больше не будет выполняться или была прервана", false означает, что
задачу отменить нельзя, она или уже выполняется, или завершилась.
Поток не уничтожается при cancel(true), вызывается Thread.interrupt(), который прерывает задачу. Поток остается, но без
данной задачи.
Прерывание кооперативное. Если код задачи не проверяет Thread.interrupt() и не реагирует на InterruptedException, задача
продолжит работу даже после cancel(true).

После успешного cancel():
- isCancelled() - true;
- isDone() - true;
- get() - CancellationException.

Пример кода
```java
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
public class Main {
    static void main() throws Exception {
    ExecutorService pool = Executors.newSingleThreadExecutor();
    Future<Integer> future = pool.submit(() -> {
        System.out.println("Задача начала работу");
            try {
                    Thread.sleep(5000);//задача долго спит
                } catch (InterruptedException e){
                    System.out.println("Задачу прервали: ");
                    return -1;
                }
        return 42;});
    Thread.sleep(500);//даем немного задаче поработать
    boolean cancelled = future.cancel(true);//пытаемся отменить с прерыванием
    System.out.println("cancel вернул "+cancelled);
    System.out.println("isDone вернул: "+future.isDone());
    System.out.println("isCancelled вернул "+future.isCancelled());
    try {
        future.get();
    } catch (CancellationException e){
        System.out.println("get() после cancelled -> CancellationException");
    }
    pool.shutdown();
    }
}
```
Результат вывода будет
```
Задача начала работу
Задачу прервали: 
cancel вернул true
isDone вернул: true
isCancelled вернул true
get() после cancelled -> CancellationException
```

## 11.
shutdown(), shutdownNow(), awaitTermination() - это управление жизненным циклом ExecuteService:

- shutdown() - запрещает прием новых задач. Уже принятые выполняются до конца.
- shutdownNow() - пытается остановить все выполняющиеся задачи через interrupt(), а задачи, выполнение которых еще не
  началось - отменяет.
- awaitTermination(timeout, unit) - блокирует текущий поток до завершения пула или истечения timeout. Возвращает true,
  если поток завершился.

Пример кода со всеми тремя методами:
```java
import java.util.concurrent.*;
public class Main {
    static void main() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Integer> future1 = pool.submit(() -> {
            System.out.println("Первая задача начала работу");
            try {
                Thread.sleep(500);
            }  catch (InterruptedException e) {
                System.out.println("Первая задача завершена принудительно");
                return -1;
            }
            return 42;});
        Future<Integer> future2 = pool.submit(() -> {
            System.out.println("Вторая задача начала работу");
            try {
                Thread.sleep(5000);
            }  catch (InterruptedException e) {
                System.out.println("Вторая задача завершена принудительно");
                return -1;
            }
            return 52;}
        );
        pool.shutdown();//мягкое завершение задачи
        boolean finished = pool.awaitTermination(600, TimeUnit.MILLISECONDS);
        if(!finished){
            pool.shutdownNow();//принудительно
        }
        System.out.println(future1.get());
        System.out.println(future2.get());
        System.out.println("Пул завершен");
    }
}
```
Вывод будет такой
```
Первая задача начала работу
Вторая задача начала работу
42
Вторая задача завершена принудительно
-1
Пул завершен
```
Если поменять timeout на 300 мс, то обе задачи будут завершены принудительно и результат вывода поменяется. Так как
awaitTermination() дает результат true через 300 мс, обе задачи находятся в своих потоках.
```
Первая задача начала работу
Вторая задача начала работу
Вторая задача завершена принудительно
Первая задача завершена принудительно
-1
-1
Пул завершен
```
Если поменять timeout на 6000, то обе задачи штатно будут выполнены и interrupt() для принудительного завершения задач
выполнен не будет.
```
Первая задача начала работу
Вторая задача начала работу
42
52
Пул завершен
```

Как устроен флаг прерывания?
У каждого потока есть boolean-флаг "Я прерван". Он становится true, когда вызывается прерывание thread.interrupt().
Когда поток находится в sleep, wait, join и т.д. и его прерывают, то происходит следующее:
1. Метод бросает InterruptedException.
2. Флаг прерывания при этом остается false.

То есть после выхода из catch(InterruptedException e){} флаг false, хотя прерывание было совершено. Если поставить снова
флаг true после обработки исключения
```java
catch (InterruptedException e) {
    System.out.println("Задачу прервали");
    Thread.currentThread.interrupt();
    return;
        }
```
То флаг восстановит свое значение и если потребуется получить информацию о том, был ли поток прерван, то можем спокойно
ее получить. Флаг не обязательно восстанавливать, это необходимо, если по коду нам будет требоваться знание о том,
прерывались ли задачи.

## Задача на все пройденные темы

Условие

Есть 15 заказов. Каждый заказ — это задача, которая:
- «обрабатывается» от 50 до 100 миллисекунд (имитация через Thread.sleep);
- возвращает сумму заказа (случайное число от 100 до 1000).
  Требования к реализации:
1. Создай три разных пула:
    1. newFixedThreadPool(2) — для основной обработки заказов;
    2. newSingleThreadExecutor() — для последовательной записи логов;

2. Часть задач отправь через execute() (только логирование), часть — через submit() (обработка заказов с возвратом суммы).
3. Для каждой задачи обработки заказа сохрани Future<Integer>.
4. После отправки всех задач:
    1. дождись завершения первых трёх заказов через get() и выведи их суммы;
    2. проверь isDone() у остальных;
    3. один из ещё не завершённых заказов отмени через cancel(true).

5. Корректно заверши все пулы:
    1. вызови shutdown();
    2. подожди через awaitTermination(5, TimeUnit.SECONDS);
    3. если пул не успел завершиться — вызови shutdownNow().

6. В задачах, которые могут быть прерваны, корректно обрабатывай InterruptedException и восстанавливай флаг прерывания.

7. В конце выведи:
    1. общую сумму успешно обработанных заказов;
    2. сколько заказов было отменено;
    3. сколько заказов ещё выполнялось на момент отмены.

В результате выполнения задачи было выявлено много нюансов. 
Самые главные из них:
- Если несколько потоков работает, то надо явно завершать их все в конце, иначе программа не завершает свою работу.
- Если один поток вложен в другой и внешний поток может быть завершен прерыванием, то надо обрабатывать исключение
RejectedExecutionException. Это непроверяемое исключение, когда пул вызвал shutdown, а задача пытается взять поток
execute(()) на выполнение.
- Если я вызвал cancel у задачи, то даже если было прерывание задачи, оно может поменять флаг на isCancelled и не
попасть в нужные расчеты.
- Если я внутри задачи обрабатываю исключение и не передаю его наверх, то ловить это исключение наверху нельзя, оно
обрабатывается внутри задачи.
- shutdownNow() прерывает работающие задачи, а те, которые в очереди просто пропадают, они не запускаются, исключения
не проверяются.
- InterruptionException в main выполнится только если сам метод main был остановлен.
- Если я хочу точно контролировать, какие задачи отменены, а какие прерваны, то сначала надо завершить все задачи, а
только потом смотреть результат. Делать это одновременно не желательно - потому что можно упустить проверку задачи или
ее исключение. 
- Результирующий код не идеален, потому что использует внутри кода execute. Эти задачи не отследить кроме как логами,
поэтому определить, прерваны они или завершены или отменены невозможно.
# Темы и цели третьего дня интенсива. Результаты их выполнения

1. CompletableFuture. 
2. supplyAsync() и runAsync(). 
3. thenApply() и thenAccept(). 
4. thenRun(). 
5. thenCompose(). 
6. thenCombine(). 
7. allOf() и anyOf(). 
8. exceptionally(). 
9. handle(). 
10. whenComplete(). 
11. complete() и completeExceptionally(). 
12. Передача собственного ExecutorService в асинхронные операции.

# 1. CompletableFuture

CompletableFuture - основной способ для асинхронного программирования на Java. В отличие от обычного Future позволяет строить
цепочки операций, передавать результат между задачами, комбинировать несколько независимых вычислений и полноценно
обрабатывать ошибки бещ блокировок.

# 2. supplyAsync() и runAsync().

Функция runAsync() - позволяет запускать задачу без возвращаемого результата.
Функция supplyAsync(Supplier<T>) - запускает задачу с возвращаемым результатом.

Оба метода имеют перегрузки с Executor (очень важно для контроля пулов потоков).

```java
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

ExecutorService executor = Executors.newFixedThreadPool(4);
//задача без результата
CompletableFuture<Void> run = CompletableFuture.runAsync(() -> {
    System.out.println("Задача без результата: "+Thread.currentThread().getName());
},executor);
//задача с результатом
CompletableFuture<String> supply = CompletableFuture.supplyAsync(() ->{
    System.out.println("Задача с результатом "+Thread.currentThread().getName());
    return "Результат";
},executor);

supply.thenAsync(System.out::println);
```
Этот код - точка входа. Отсюда будут строиться все остальные способы работы с потоками.


# 3. thenApply() и thenAccept().

thenApply(Function<T,U>)- преобразует результат (аналог map).
thenAccept(Consumer<T>) - потребляет результат (ничего не возвращает).

```java
import java.util.concurrent.CompletableFuture;

CompletableFuture.supplyAsync(() ->"userID=42")
        .thenApply(id -> id.replace("userID=",""))//"42"
        .thenApply(Integer::parseInt)//42
        .thenApply(n ->n*10)//420
        .thenAccept(result -> System.out.println("Итог "+result))/
```

# 4. thenRun()

thenRun(Runnable) - выполняется после завершения, результат не нужен.

```java
import java.util.concurrent.CompletableFuture;

CompletableFuture.supplyAsync(() -> "userID=42")
        .thenRun(()->
        System.out.println("Цепочка завершена"));
```
Последовательная обработка результата без блокирующего get()

# 5. thenCompose()

thenCompose - метод класса CompletableFuture. Он принимает функцию, которая сама возвращает новый CompletableFuture,
и разворачивает вложенность. Вместо CompletableFuture<completableFuture<T>> получаем плоский CompletableFuture<T>

```java
//плохо - получим CompletableFuture<CompletableFuture<String>>

import java.awt.event.ComponentListener;
import java.util.concurrent.CompletableFuture;

CompletableFuture<CompletableFuture<String>> bad = CompletableFuture.supplyAsync(() ->"order-123")
        .thenApply(orderId -> fetchDetailsAsync(orderId));//возвращает CF
//хорошо
CompletableFuture<String> good = CompletableFuture.supplyAsync(() -> "order-123")
        .thenCompose(orderId -> fethDetailsAsync(orderId));

private static CompletableFuture<String> fetchDetailsAsync(String orderId) {
return CompletableFuture.supplyAsync(() -> "Details for "+orderId);
}
```

# 6. thenCombine()

thenCombine() - это метод класса CompletableFuture, который объединяет результаты двух независимых асинхронных задач, 
когда они завершаются. Он принимает второй CompletableFuture и функцию, которая берет эти два результата и возвращает 
новый.
Обе задачи могут выполняться независимо друг от друга (например в фоновых потоках через supplyAsync()).
thenCombine сработает только когда обе задачи завершатся.
В отличие от thenAcceptBoth (который ничего не возвращает), thenCombine возвращает новый CompletableFuture с итоговым 
результатом объединения.

```java
import java.util.concurrent.CompletableFuture;

CompletableFuture<Integer> priceFuture = CompletableFuture.supplyAsync(() -> 1000);
CompletableFuture<Double> discountFuture = CompletableFuture.supplyAsync(() -> 0.15);
CompletableFuture<Double> finalPriceFuture = priceFuture.thenCombine(
        discountFuture,
        (price,discount) -> price*(1-discount)
);
System.out.println(finalPriceFuture.join());//850
```
Главное:

| Метод       | Что делает                                                 | Когда применяется                    |
|-------------|------------------------------------------------------------|--------------------------------------|
| thenApply   | Преобразует T → U                                          | Синхронное преобразование результата |
| thenCompose | Преобразует T → CompletableFuture<U> и разворачивает его   | Когда следующий щаг сам асинхронный  |
| thenCombine | Берет результаты двух независимых futures и комбинирует их | Параллельные независимые вычисления  |

# 7. allOf() и anyOf()

allOf - метод класса CompletableFuture. Ждет завершения всех переданных задач. Возвращает CompletableFuture<Void>.
Если хотя бы одна задача завершилась исключением, итоговый completableFuture тоже завершится с ошибкой.

anyOf - метод класса CompletableFuture. Ждет завершения хотя бы одной из переданных задач (успешно или с ошибкой).
Возвращает CompletableFuture<Object> с результатом первой завершившейся задачи (потребуется приведение типа).
Пример использования allOf

```java
import java.util.concurrent.CompletableFuture;

CompletableFuture<String> userfuture = CompletableFuture.supplyAsync(() -> "Layla");
CompletableFuture<Integer> scoreFuture = CompletableFuture.supplyAsync(() -> 1000);
CompletableFuture<Void> all = CompletableFuture.allOf(userfuture,scoreFuture);

all.thenRun(() -> {
    String user = userfuture.join();
    Integer score = scoreFuture.join();
    System.out.println(user+": "+score)
        });//Layla: 1000
```
Пример anyOf

```java
import java.util.concurrent.CompletableFuture;

CompletableFuture<String> f1 = CompletableFuture.supplyAsync(() -> "A");
CompletableFuture<String> f2 = CompletableFuture.supplyAsync(() -> "B");
CompletableFuture<String> f3 = CompletableFuture.supplyAsync(() -> "C");

CompletableFuture<String> any = CompletableFuture.anyOf(f1, f2, f3);

any.thenRun(result -> System.out.println("Первый: "+result));
```
# 8. exceptionally()

exceptionally() перехватывает исключение из предыдущего этапа асинхронной задачи и возвращает резервное значение
или результат обработки ошибки.
Вызывается на CompletableFuture<T> и принимает функцию Function<Throwable, ? extends ?>.
Срабатывает только если предыдущий этап завершился с исключением. Если ошибки не было, то результат передается 
дальше без изменений. Позволяет восстановить выполнение цепочки: код после exceptionally получит возвращенное им 
значение вместо падения с ошибкой.

```java
import java.util.concurrent.CompletableFuture;

CompletableFuture<String> future = CompletableFuture.supplyAsync(()->{
    if (true) throw new RuntimeException("Сбой загрузки");
    return 'Данные';
})
        .exceptionally(ex -> "Значение по умолчанию: "+ex.getMessage());

System.out.println(future.join());
```
Результат вывода:
```
Значение по умолчанию: java.lang.RuntimeException: Сбой загрузки
```

# 9. handle()

В отличие от exceptionally возвращает значение и при успехе и при ошибке.
Получает (result, throwable) - позволяет трансформировать любой исход.

```java
import java.util.concurrent.CompletableFuture;

CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> "data");
future.handle((result, ex) ->{
    if (ex!=null) return "Ошибка: "+ex.getMessage();
    return "OK: "+result;
        })
                .thenAccept(System.out::println);
```

# 10. whenComplete()

whenComplete() запускает заданное действие после завершения асинхронной задачи как при успехе, так и при ошибке. Метод 
принимает функцию BiConsumer<? super T,? super Throwable> и получает два аргумента:
- результат задачи (или null если завершилась ошибкой)
- исключение Throwable (или null если задача завершилась успешно)

Не меняет исход задачи, whenComplete пропускает дальше тот же результат или то же исключение, с которым завершился 
предыдущий этап. Работает как finally: хорошо подходит для побочных эффектов, например логирования, сбора метрик, 
освобождения ресурсов или уведомлений.

```java
import java.util.concurrent.CompletableFuture;

CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> "data");
future.whenComplete((result, ex) -> {
    if (ex!=null) System.err.println("Лог ошибки: "+ex);
    else System.out.println("Лог успеха: "+result);
        })
                .thenAccept(System.out::println);
```
Вывод программы
```
Лог успеха: data
data
```

# 11. complete() и completeExceptionally()

Методы позволяют вручную завершить асинхронную задачу: успешно с результатом или с ошибкой.
boolean complete(T value) завершает CompletableFuture переданным значением value. Возвращает true, если состояние 
изменилось с незавершенного на завершенное, и false, если задача уже была ранее завершена.
boolean completeExceptionally() завершает CompletableFuture исключением ex. Возвращает true, если вызов перевел задачу 
в состояние завершения с ошибкой. Возвращает false, если задача уже завершена.

Особенности: 
- Срабатывают только один раз. Повторные вызовы complete() или completeExceptionally() ничего не 
перезаписывают и возвращают false.
- Не прерывают текущий поток. Вызов completeExceptionally() не выбрасывает исключение в текущем потоке -
- код после него продолжит выполняться, а ошибка появится при чтении результата -
  (get(), join()) или в обработчиках handle(), exceptionally().
- Запуск зависимых задач. После успешного ручного завершения запускаются все привязанные к этому CompletableFuture
коллбэки и этапы цепочки.

```java
import java.util.concurrent.CompletableFuture;

CompletableFuture<String> future = new CompletableFuture<>();
//в другом месте
new Thread(() -> {
    try{
        Thread.sleep(1000);
        future.complete("Готово вручную");
//или future.completeExceptionally(new RuntimeException("Ошибка"));
    } catch (InterruptedException e)
            {
                future.completeExceptionally(e);
            }
        }
        }).start();
future.thenAccept(System.out::println)
```
Нужен в основном для интеграции с легаси, коллбэками, внешними событиями.

# 12. Передача собственного ExecutorService в асинхронные операции

По умолчанию *Async-методы используют ForkJoinPool.commonPool().
ForkJoinPool - это пул потоков, специально разработанный для задач в стиле "разделяй и властвуй". Он очень
эффективен для коротких вычислительных задач.
ForkJoinPool.commonPool() - это один общий (статический) экземпляр такого пула на всю JVM. Его создает сама Java при 
старте. Именно он используется:
- в параллельных стримах (parallelStream()),
- CompletableFuture, когда вызываю методы без явного Executor,
- некоторыми другими внешними механизмами JDK.

Если одна часть приложения или библиотека) сильно нагружает его блокирующими задачами, то страдают все остальные, кто 
тоже использует commonPool (включая параллельные стримы). Предназначен для коротких CPU-bound задач.
"Разделяй и властвуй" отлично работает, когда задачи быстро завершаются и не блокируют поток. Если туда класть долгие 
I/O-операции (сетевые запросы, чтение из БД, Thread.sleep, get() и т.п.), пул может забиться.
Пул не управляется вручную. Нельзя корректно завершить его с помощью shutdown, нельзя настроить его очередь, политику
отклонения.

Для реальных приложений практически всегда лучше передавать свой Executor.
Так: 
- изолируются разные типы нагрузки,
- контролируется размер пула,
- можно мониторить и настраивать пул,
- не влияет на параллельные стримы и чужой код.

В обычной разработке при работе с асинхронными задачами (особенно I/O) почти всегда стоит явно передавать 
ExecutorService.

# Задача на все темы дня

Реализуйте конвейер обработки заказа:
- Асинхронно получить данные пользователя по userId (supplyAsync + свой Executor).
- Параллельно:
  - Получить список товаров в корзине пользователя. 
  - Получить текущий баланс пользователя. 
- Объединить результаты (thenCombine / allOf). 
- Проверить, хватает ли баланса. Если нет — восстановиться через exceptionally / handle 
(например, вернуть статус «Недостаточно средств»). 
- Если хватает — асинхронно списать деньги и создать заказ (thenCompose, потому что списание возвращает 
новый CompletableFuture). 
- В конце залогировать результат через whenComplete и вывести финальный статус через thenAccept. 
- Добавьте возможность вручную завершить один из промежуточных futures через complete() (например, для тестирования 
таймаута).

Требования к решению:
- Использовать собственный ExecutorService (хотя бы один). 
- Показать разницу: где thenApply, где thenCompose, где thenCombine. 
- Обработать как успешный, так и ошибочный сценарий. 
- Не использовать блокирующий get() в основном потоке (кроме, возможно, финального ожидания для демонстрации)

Кусок кода ниже не является грамотным:
```java
Account account = new Account(234534);
ExecutorService executor = Executors.newSingleThreadExecutor();
    CompletableFuture<Void> future = CompletableFuture.supplyAsync(account::getID,executor)
            .thenAccept(result -> System.out.println("ID пользователя: "+result));
    executor.shutdown();
    Thread addAllShop = new Thread(() -> {
        try {
            for (int i = 0; i < 10; i++) {
                account.addShopList("Товар №"+ i);
            }
        } catch (Exception e) {
            System.out.println("Ошибка добавления товара");
        }
    });
    addAllShop.start();
    addAllShop.join();
```
Здесь при работе с CompletableFuture вызвали стандартный Thread. А потом установили join() - метод заблокирует 
следующие задачи, пока эта не решится, что делает бессмысленным CompletableFuture, так как он предназначен именно для 
асинхронного распределения задач.
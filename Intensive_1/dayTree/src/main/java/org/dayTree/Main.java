package org.dayTree;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

public class Main {

    static void main()  {
Account account = new Account(234534);
ExecutorService executor = Executors.newSingleThreadExecutor();
    CompletableFuture.supplyAsync(account::getID,executor)
            .thenAccept(result -> System.out.println("ID пользователя: "+result));
    //чтобы запустить код через complete надо убрать supplyAsync в future и потом передать результат
        //legacy.newMetod(result) {
        //обработка результата newResult
        // future.complete(newResult);
        // }
  CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {//использовали supplyAsync потому что
      // передаем результат по цепочке
        for (int i = 0; i < 10; i++) {
            account.addShopList("Товар №"+i);
        }
        return account.getBalance();
    },executor)
            .thenApply(result -> {//thenApply потому что нужно вытащить баланс на аккаунте
                account.addBalance(ThreadLocalRandom.current().nextInt(1000));
            return account.getBalance();})
            .thenApply(balance -> {
                if (account.getBalance()<400) {
                        throw new RuntimeException("Недостаточно средств");
                }
                    return balance;
            })
            .whenComplete((balance, ex) -> {//здесь собираем лог обработки покупки
                if (ex != null) {
                    System.err.println("Лог ошибки "+ex);
                } else {
                    System.err.println("Лог успеха "+balance);
                }
            })
            .handle((balance,ex) ->{//здесь обрабатываем успешный результат и ошибку
                if (ex != null) {
                    return "Покупка невозможна: "+ex.getMessage();
                } else {
                    account.addBalance(-400);
                    account.addShopList("Новый товар");
                    return "Успешная покупка";
                }
            })
            .exceptionally(ex -> "Ошибка покупки: "+ex);//здесь вытаскиваем ошибку, использовать надо
        // не совместно с handle, так как он и сам вытаскивает ошибку и обрабатывает ее
            future.thenAccept(System.out::println);//здесь вытаскиваем результат
    executor.shutdown();

ExecutorService executor2 = Executors.newFixedThreadPool(2);
CompletableFuture<String> future1 = CompletableFuture.supplyAsync(() ->"Список покупок: "+account.getShoppingList().toString(),executor2);
CompletableFuture<String> future2 = CompletableFuture.supplyAsync(() ->". Баланс: "+account.getBalance(),executor2);
CompletableFuture<Void> futureCompletable= CompletableFuture.allOf(future1,future2);
    futureCompletable.thenRun(() -> {
        String listShop = future1.join();
        String balance = future2.join();
        System.out.println(listShop+balance);
    });
    executor2.shutdown();
    }
}

class Account {
    private final long ID;
    private final AtomicLong balance =  new AtomicLong(0);
    private final List<String> listShopping =  new CopyOnWriteArrayList<>();
    public Account(long ID) {
        this.ID = ID;
    }
    public long getID() {
        return ID;
    }
    public long getBalance() {
        return balance.get();
    }
    public void addBalance(long amount) {
        balance.updateAndGet(value -> value + amount);
    }
    public List<String> getShoppingList() {
        return listShopping;
    }
    public void addShopList(String purchase) {
        listShopping.add(purchase);
    }
}


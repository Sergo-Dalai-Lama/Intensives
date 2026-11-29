package org.dayTwo;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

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
            account.addBalance(ThreadLocalRandom.current().nextInt(500));
            map.put(account.getId(), account);
        }
    TaskTransfer taskTransfer = new TaskTransfer();//создали экземпляр на очередь из макс 7 значений
        //производитель переводов (отдельный поток кладет переводы в очередь)

        ExecutorService executorConsumer = Executors.newFixedThreadPool(2);
           Thread threadProducer = new Thread(()-> {
               while(running) {
                   try {
                       taskTransfer.addTask(transferCallable());
                       Thread.sleep(20);
                   } catch (InterruptedException e) {
                       Thread.currentThread().interrupt();
                   }
               }
            }, "Producer");
            //потребители переводов (два потока вытаскивают переводы из очереди)

                for (int i = 0; i < 2; i++) {
                    executorConsumer.submit(()-> {
                        while (running&&taskTransfer.isEmpty()) {
                            try {
                                Callable<Boolean> resultCallable = taskTransfer.takeTask();
                                makeTransfer(resultCallable);
                            } catch (Exception e) {
                                System.out.println("Ошибка забора перевода");
                            }
                        }
                    }, "Consumer");
                }
        threadProducer.start();
        thread.join();
        threadProducer.join();
        executorConsumer.shutdown();
        executorConsumer.awaitTermination(1, TimeUnit.SECONDS);
        executorTransfer.shutdown();
        executorConsumer.awaitTermination(1, TimeUnit.SECONDS);
        System.out.println("Останов программы");
        System.out.println("Сумма балансов на всех аккаунтах: "+map.values().stream().mapToLong(Account::getBalance).sum());
    }
    static void makeTransfer(Callable<Boolean> callable) {//уже делает перевод
      try {
          Future<Boolean> resultFuture = executorTransfer.submit(callable);
          boolean result = resultFuture.get();
          System.out.println("Результат перевода "+result);
      } catch (Exception e) {
          System.out.println("Ошибка перевода");
      }

    }
    static Callable<Boolean> transferCallable() {//возвращает возможный перевод, но еще не переведено
        return () -> {
            long amount = ThreadLocalRandom.current().nextInt(0,500);
            long fromAccountId = ThreadLocalRandom.current().nextInt(0,map.size());
            long toAccountId;
            do {
                toAccountId = ThreadLocalRandom.current().nextInt(0,map.size());
            } while (fromAccountId==toAccountId);
            return transfer(map.get(fromAccountId),map.get(toAccountId),amount);
        };//это callable
    }

   static boolean transfer(Account from, Account to, long amount) {
        if (from==null||to==null) {
            return false;
        }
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

    private final BlockingQueue<Callable<Boolean>> blockingQueue = new ArrayBlockingQueue<>(10);//создали очередь из n
    TaskTransfer() {
    }
    public void addTask(Callable<Boolean> task) throws InterruptedException {//положили перевод в очередь
        blockingQueue.add(task);
    }
    public Callable<Boolean> takeTask() throws InterruptedException {//забрали перевод из очереди
        return blockingQueue.poll(45, TimeUnit.MILLISECONDS);
    }

    public boolean isEmpty() {
        return blockingQueue.isEmpty();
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

}

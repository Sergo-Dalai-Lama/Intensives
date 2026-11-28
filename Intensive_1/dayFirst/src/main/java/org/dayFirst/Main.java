package org.dayFirst;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
public class Main {
   private final static ExecutorService logOrder = Executors.newSingleThreadExecutor();//пул для логов
    static void main() throws ExecutionException, InterruptedException {

    ExecutorService orderProcess = Executors.newFixedThreadPool(2);//пул для ордеров
    List<Future<Integer>> futures = new ArrayList<>();//хранит результаты ордеров
    for (int i =0;i<15;i++) {
        int finalI = i;
        if (i%3==0) {
                    try {
                        orderProcess.execute(() -> order(finalI));
                    } catch (RejectedExecutionException e) {
                        System.out.println("Задача не принята. Вызван shutdown");
                    }
        } else  {
            Future<Integer> future = orderProcess.submit(() -> order(finalI));
            futures.add(future);
        }
    }
    System.out.println("Сумма заказа 1: "+futures.get(0).get());
    System.out.println("Сумма заказа 2: "+futures.get(1).get());
    System.out.println("Сумма заказа 3: "+futures.get(2).get());

    for (int i =3;i<futures.size();i++) {
    System.out.println("Статус isDone: "+futures.get(i).isDone());
    }

    orderProcess.shutdown();

    boolean finished = orderProcess.awaitTermination(90, TimeUnit.MILLISECONDS);
    if (!finished) {
        for (int i =0;i<futures.size();i++) {
            if (!futures.get(i).isDone()) {
                if (i>=futures.size()-3) {
                    orderProcess.shutdownNow();
                }
            }
        }
    }

    int sum = 0;
    int countInterrupt = 0;
    int countCancelled = 0;

    for (Future<Integer> future : futures) {
        if (future.isCancelled()){
            countCancelled++;
            continue;
        }
        try {
            Integer result = future.get(150, TimeUnit.MILLISECONDS);
            if (result <= 0) {
                countInterrupt++;
            } else {
                sum += result;
            }
        } catch (CancellationException e) {
            countCancelled++;
        } catch (ExecutionException e) {
            System.out.println("Задача упала");
        } catch (TimeoutException e) {
             countCancelled++;
             System.out.println("Время выполнения задачи истекло");
        } catch (InterruptedException e) {
            countInterrupt++;
            Thread.currentThread().interrupt();
        }
    }
    System.out.println("Сумма успешных заказов: "+sum);
    System.out.println("Количество прерванных заказов: "+countInterrupt);
    System.out.println("Количество отмененных заказов: "+countCancelled);

    logOrder.shutdown();
    try {
    if (!logOrder.awaitTermination(1, TimeUnit.SECONDS)) {
        logOrder.shutdownNow();
    }
    }catch (InterruptedException e){
    logOrder.shutdownNow();
    Thread.currentThread().interrupt();
    }
    }

    private static int order(int finalI) {
        int imitationWork = ThreadLocalRandom.current().nextInt(50,100);
        try {
            Thread.sleep(imitationWork);
            safeLog("Обработка заказа №"+finalI+" выполнена");
        } catch (InterruptedException e) {
            safeLog("Обработка заказа №"+finalI+" прервана");
            Thread.currentThread().interrupt();
            return -1;
        }
        return ThreadLocalRandom.current().nextInt(100, 1000);
    }

    private static void safeLog(String message) {
        if (logOrder.isShutdown()) {
            System.out.println(message);
            return;
        }
        try {
            logOrder.execute(() -> System.out.println(message));
        } catch (RejectedExecutionException e) {
            System.out.println(message);
        }
    }
}

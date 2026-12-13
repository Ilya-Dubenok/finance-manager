package org.example.finmanager.adapter.inbound.web.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Пускает по одному запросу, меняющему данные. Сервисы читают кошелёк, меняют его и записывают
 * обратно без общей блокировки, а HTTP-запросы идут параллельно: без этого две операции одного
 * пользователя могли бы затереть друг друга. Чтения блокировки не берут: кошелёк неизменяемый.
 */
@Component
public class MutationLockInterceptor implements HandlerInterceptor {

  private static final Set<String> READ_ONLY_METHODS = Set.of("GET", "HEAD", "OPTIONS");

  private final ReentrantLock lock = new ReentrantLock();

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) {
    if (isMutation(request)) {
      lock.lock();
    }
    return true;
  }

  @Override
  public void afterCompletion(
      HttpServletRequest request,
      HttpServletResponse response,
      Object handler,
      Exception exception) {
    if (isMutation(request) && lock.isHeldByCurrentThread()) {
      lock.unlock();
    }
  }

  private boolean isMutation(HttpServletRequest request) {
    return !READ_ONLY_METHODS.contains(request.getMethod());
  }
}

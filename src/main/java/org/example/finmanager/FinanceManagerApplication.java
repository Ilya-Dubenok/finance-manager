package org.example.finmanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Точка входа: запускает HTTP-сервер. */
@SpringBootApplication
public class FinanceManagerApplication {

  /** Запускает приложение. */
  public static void main(String[] args) {
    SpringApplication.run(FinanceManagerApplication.class, args);
  }
}

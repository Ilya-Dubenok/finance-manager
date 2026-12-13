package org.example.finmanager.adapter.inbound.web;

import lombok.experimental.UtilityClass;

/** Пути REST API. */
@UtilityClass
public class ApiPaths {

  /** Общий префикс; под ним действует аутентификация. */
  public static final String API = "/api";

  /** Шаблон всех путей API. */
  public static final String API_PATTERN = API + "/**";

  /** Вошедший пользователь. */
  public static final String ME = API + "/me";

  /** Операции. */
  public static final String OPERATIONS = API + "/operations";

  /** Категории. */
  public static final String CATEGORIES = API + "/categories";

  /** Бюджеты. */
  public static final String BUDGETS = API + "/budgets";

  /** Подсчёты. */
  public static final String STATISTICS = API + "/statistics";

  /** Сводка. */
  public static final String SUMMARY = "/summary";

  /** Подсчёт по выбранным категориям. */
  public static final String TOTALS = "/totals";

  /** Переводы. */
  public static final String TRANSFERS = API + "/transfers";

  /** Экспорт. */
  public static final String EXPORT = API + "/export";

  /** Экспорт снимка. */
  public static final String SNAPSHOT = "/snapshot";

  /** Экспорт операций в CSV. */
  public static final String OPERATIONS_CSV = "/operations.csv";

  /** Импорт снимка. */
  public static final String IMPORT_SNAPSHOT = API + "/import/snapshot";
}

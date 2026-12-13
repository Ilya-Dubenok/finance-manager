package org.example.finmanager.adapter.inbound.web.controller;

import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.example.finmanager.adapter.inbound.web.ApiPaths;
import org.example.finmanager.adapter.inbound.web.dto.SummaryResponse;
import org.example.finmanager.adapter.inbound.web.mapper.WebMapper;
import org.example.finmanager.adapter.inbound.web.security.CurrentLogin;
import org.example.finmanager.application.dto.command.PeriodDto;
import org.example.finmanager.application.dto.result.CategoryTotalsDto;
import org.example.finmanager.application.dto.result.SummaryDto;
import org.example.finmanager.application.port.inbound.StatisticsPort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Подсчёты по кошельку. Границы периода необязательны, даты в формате {@code yyyy-MM-dd}. */
@RestController
@RequestMapping(ApiPaths.STATISTICS)
@RequiredArgsConstructor
public class StatisticsController {

  private final StatisticsPort statistics;
  private final WebMapper mapper;

  /** Возвращает сводку за период. */
  @GetMapping(ApiPaths.SUMMARY)
  public SummaryResponse summary(
      @CurrentLogin String login,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate to) {
    PeriodDto period = mapper.toPeriod(from, to);
    SummaryDto summary = statistics.summary(login, period);
    return mapper.toResponse(summary);
  }

  /** Считает операции по выбранным категориям; названия — повторами параметра или через запятую. */
  @GetMapping(ApiPaths.TOTALS)
  public CategoryTotalsDto totals(
      @CurrentLogin String login,
      @RequestParam List<String> categories,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          LocalDate to) {
    PeriodDto period = mapper.toPeriod(from, to);
    return statistics.totalsByCategories(login, categories, period);
  }
}

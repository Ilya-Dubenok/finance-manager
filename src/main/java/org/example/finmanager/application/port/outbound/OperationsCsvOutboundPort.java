package org.example.finmanager.application.port.outbound;

import java.util.List;
import org.example.finmanager.application.dto.model.OperationDto;

/** Представление операций в CSV. */
public interface OperationsCsvOutboundPort {

  /**
   * Превращает операции в CSV.
   *
   * @param operations операции в порядке вывода
   * @return содержимое CSV в UTF-8 с BOM
   */
  byte[] render(List<OperationDto> operations);
}

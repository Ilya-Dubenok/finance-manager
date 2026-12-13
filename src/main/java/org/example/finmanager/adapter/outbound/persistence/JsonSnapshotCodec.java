package org.example.finmanager.adapter.outbound.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.example.finmanager.application.dto.model.WalletDto;
import org.example.finmanager.application.exception.StorageIoException;
import org.example.finmanager.application.port.outbound.SnapshotCodecOutboundPort;
import org.springframework.stereotype.Component;

/** Снимки кошелька в JSON; формат тот же, что у файла кошелька. */
@Component
@RequiredArgsConstructor
public class JsonSnapshotCodec implements SnapshotCodecOutboundPort {

  /** Условное имя источника для сообщений об ошибках: у снимка нет файла. */
  private static final Path SNAPSHOT_SOURCE = Path.of("snapshot");

  private final WalletFileCodec codec;

  @Override
  public byte[] encode(WalletDto wallet) {
    try {
      return codec.encode(wallet);
    } catch (JsonProcessingException e) {
      throw new StorageIoException(SNAPSHOT_SOURCE, e.toString());
    }
  }

  @Override
  public WalletDto decode(byte[] content) {
    return codec.decode(SNAPSHOT_SOURCE, content);
  }
}

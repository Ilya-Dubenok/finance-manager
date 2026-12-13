package org.example.finmanager.adapter.outbound.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.example.finmanager.adapter.outbound.persistence.mapper.WalletFileMapperImpl;
import org.example.finmanager.application.dto.model.WalletDto;
import org.example.finmanager.application.exception.StorageFormatException;
import org.example.finmanager.application.service.FrExample;
import org.example.finmanager.config.AppConfig;
import org.junit.jupiter.api.Test;

public class JsonSnapshotCodecTest {

  private final WalletFileCodec fileCodec =
      new WalletFileCodec(new AppConfig().walletFileObjectMapper(), new WalletFileMapperImpl());
  private final JsonSnapshotCodec codec = new JsonSnapshotCodec(fileCodec);

  @Test
  public void encodedSnapshotIsDecodedBackUnchanged() {
    WalletDto wallet = FrExample.wallet();

    byte[] content = codec.encode(wallet);

    assertThat(codec.decode(content)).isEqualTo(wallet);
  }

  @Test
  public void ownerFromTheSnapshotIsKept() {
    byte[] content = "{\"version\": 1, \"owner\": \"mallory\"}".getBytes(StandardCharsets.UTF_8);

    assertThat(codec.decode(content).owner()).isEqualTo("mallory");
  }

  @Test
  public void malformedContentIsFormatError() {
    byte[] content = "not json".getBytes(StandardCharsets.UTF_8);

    assertThatThrownBy(() -> codec.decode(content)).isInstanceOf(StorageFormatException.class);
  }

  @Test
  public void emptyContentIsFormatError() {
    assertThatThrownBy(() -> codec.decode(new byte[0]))
        .isInstanceOf(StorageFormatException.class);
  }
}

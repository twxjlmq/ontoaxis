package io.ontoaxis.app;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import io.ontoaxis.web.storage.QuarantineStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 使用独立临时卷测试字节上限与失败清理，不接触实际原件。 */
class QuarantineStoreTest {

	@TempDir
	Path root;

	@Test
	void verifiesContentAndIsolatesFiles() throws Exception {
		var store = new QuarantineStore(this.root);
		byte[] data = new byte[65537];
		var one = store.stage(new ByteArrayInputStream(data), data.length, Duration.ofSeconds(5));
		var two = store.stage(new ByteArrayInputStream(data), data.length, Duration.ofSeconds(5));
		assertThat(one.key()).isNotEqualTo(two.key());
		assertThat(one.sha256()).isEqualTo(two.sha256());
		assertThat(store.verify(one)).isTrue();
		data[0] = 1;
		Files.write(this.root.resolve(one.key().toString()), data);
		assertThat(store.verify(one)).isFalse();
		assertThat(store.verify(two)).isTrue();
	}

	@Test
	void rejectsInvalidOrInterruptedStreams() throws Exception {
		var store = new QuarantineStore(this.root);
		InputStream broken = new InputStream() {
			@Override
			public int read() throws IOException {
				throw new IOException("interrupted");
			}
		};
		for (InputStream input : java.util.List.of(broken, new ByteArrayInputStream(new byte[0]),
				new ByteArrayInputStream(new byte[32769]))) {
			assertThatThrownBy(() -> store.stage(input, 32768, Duration.ofSeconds(1))).isInstanceOf(IOException.class);
		}
		assertThatThrownBy(() -> new QuarantineStore(this.root.resolve("missing"))).isInstanceOf(IOException.class);
		assertThat(this.root).isEmptyDirectory();
	}

}

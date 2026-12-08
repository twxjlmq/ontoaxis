package io.ontoaxis.access.security.permission;

import io.ontoaxis.platform.dto.CheckedEntryDTO;
import io.ontoaxis.platform.security.context.CheckedEntryContext;

/**
 * 隔离本次入口检查结果，嵌套调用完成或异常后恢复原上下文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultCheckedEntryContext implements CheckedEntryContext {

	private final ThreadLocal<CheckedEntryDTO> entries = new ThreadLocal<>();

	@Override
	public CheckedEntryDTO current() {
		CheckedEntryDTO entry = this.entries.get();
		if (entry == null) {
			throw new IllegalStateException("缺少入口检查上下文");
		}
		return entry;
	}

	CheckedEntryDTO replace(CheckedEntryDTO entry) {
		CheckedEntryDTO previous = this.entries.get();
		this.entries.set(entry);
		return previous;
	}

	void restore(CheckedEntryDTO previous) {
		if (previous == null) {
			this.entries.remove();
		}
		else {
			this.entries.set(previous);
		}
	}

}

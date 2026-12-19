package io.ontoaxis.object.service;

import java.util.List;
import java.util.function.Supplier;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.object.dto.ActionResultDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.OntologyEditDTO;
import io.ontoaxis.object.dto.OntologyReadDTO;

/**
 * 以当前身份和已发布动作解析本体变更计划。试算与读取各自在短事务内重放步骤并回滚， 前序新建对象和关联仅返回 @1 等稳定引用。正式执行限外部已确认的动作入口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface OntologySimulationService {

	/**
	 * 在本次同步调用中共享动作、对象和关联视图，模型请求期间不占用数据库连接。
	 * @param actor 发起人
	 * @param work 当前测试或函数
	 * @param <T> 返回类型
	 * @return 已通过快照校验的结果
	 */
	<T> T isolated(AuthenticatedIdentity actor, Supplier<T> work);

	/**
	 * @param actor 发起人
	 * @return 当前作用域观察到的数据版本，未访问本体时为空
	 */
	Long revision(AuthenticatedIdentity actor);

	/**
	 * 发布和运行时校验对象类型版本及属性可见性。
	 * @param actor 当前主体
	 * @param typeId 对象类型
	 * @param release 类型发布版本
	 * @param property 属性编码
	 */
	void validateProperty(AuthenticatedIdentity actor, String typeId, long release, String property);

	/**
	 * @param actor 发起人
	 * @param edits 顺序执行的动作
	 * @return 逐步变更预览，不产生已提交的业务记录
	 */
	List<ActionResultDTO> simulate(AuthenticatedIdentity actor, List<OntologyEditDTO> edits);

	/**
	 * 在同一回滚事务中验证本轮所有读取与步骤结果，避免跨模型请求混用变化前后的对象。
	 * @param actor 发起人
	 * @param edits 模拟步骤
	 * @param expected 各动作的原始模拟预览
	 * @param reads 读取时机和快照版本
	 */
	void verify(AuthenticatedIdentity actor, List<OntologyEditDTO> edits, List<ActionResultDTO> expected,
			List<OntologyReadDTO> reads);

	/**
	 * @param actor 发起人
	 * @param edits 读取前已执行的动作，允许为空
	 * @param typeId 对象类型
	 * @param objectId 对象标识或前序动作引用
	 * @param expectedVersion 场景内预期版本，零表示读取最新值
	 * @return 当前可见的场景内对象
	 */
	ObjectInstanceDTO read(AuthenticatedIdentity actor, List<OntologyEditDTO> edits, String typeId, String objectId,
			long expectedVersion);

	/**
	 * @param actor 发起人
	 * @param edits 已确认的动作
	 * @param expected 原始试算结果
	 * @return 与试算一致并原子执行的结果，包含实际标识
	 */
	default List<ActionResultDTO> commit(AuthenticatedIdentity actor, List<OntologyEditDTO> edits,
			List<ActionResultDTO> expected) {
		return commit(actor, edits, expected, List.of());
	}

	/**
	 * @param actor 发起人
	 * @param edits 已确认的动作
	 * @param expected 原始试算结果
	 * @param reads 运行期间依赖的对象快照
	 * @return 逐步执行结果，任一步不一致或需要审批均不写入
	 */
	default List<ActionResultDTO> commit(AuthenticatedIdentity actor, List<OntologyEditDTO> edits,
			List<ActionResultDTO> expected, List<OntologyReadDTO> reads) {
		return commit(actor, edits, expected, reads, null);
	}

	/**
	 * 正式确认时核对所有查询依赖的负责人数据版本。
	 * @param actor 发起人
	 * @param edits 已确认动作
	 * @param expected 原始试算效果
	 * @param reads 明确读取的对象
	 * @param revision 共享场景首次使用的数据版本，普通独立命令可为空
	 * @return 在同一事务内落库的结果
	 */
	List<ActionResultDTO> commit(AuthenticatedIdentity actor, List<OntologyEditDTO> edits,
			List<ActionResultDTO> expected, List<OntologyReadDTO> reads, Long revision);

}

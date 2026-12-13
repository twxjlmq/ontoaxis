package io.ontoaxis.core.repository.jpa;

import jakarta.persistence.EntityManager;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ApplicationEventPublisherAware;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactoryBean;
import org.springframework.data.jpa.repository.support.JpaRepositoryImplementation;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.core.RepositoryInformation;
import org.springframework.data.repository.core.support.RepositoryFactorySupport;

/**
 * 扩展 Spring Data 的仓储工厂，为统一仓储基类提供应用事件发布器。
 *
 * @param <R> 仓储接口
 * @param <T> 仓储实体
 * @param <ID> 实体主键
 * @author 乌草坡
 * @since 0.1.0
 */
public class EventPublishingJpaRepositoryFactoryBean<R extends Repository<T, ID>, T, ID>
		extends JpaRepositoryFactoryBean<R, T, ID> implements ApplicationEventPublisherAware {

	private ApplicationEventPublisher eventPublisher;

	/**
	 * @param repositoryInterface Spring Data 扫描到的仓储接口
	 */
	public EventPublishingJpaRepositoryFactoryBean(Class<? extends R> repositoryInterface) {
		super(repositoryInterface);
	}

	@Override
	public void setApplicationEventPublisher(ApplicationEventPublisher eventPublisher) {
		this.eventPublisher = eventPublisher;
	}

	@Override
	protected RepositoryFactorySupport createRepositoryFactory(EntityManager entityManager) {
		return new JpaRepositoryFactory(entityManager) {
			@Override
			protected JpaRepositoryImplementation<?, ?> getTargetRepository(RepositoryInformation information,
					EntityManager manager) {
				var repository = super.getTargetRepository(information, manager);
				if (repository instanceof DefaultJpaRepository<?> eventRepository) {
					eventRepository.setEventPublisher(EventPublishingJpaRepositoryFactoryBean.this.eventPublisher);
				}
				return repository;
			}
		};
	}

}

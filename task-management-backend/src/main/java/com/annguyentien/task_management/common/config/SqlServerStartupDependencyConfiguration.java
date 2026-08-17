package com.annguyentien.task_management.common.config;

import java.util.LinkedHashSet;
import java.util.Set;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("!test")
public class SqlServerStartupDependencyConfiguration {

	@Bean
	static BeanFactoryPostProcessor verifySqlServerBeforeJpa() {
		return new BeanFactoryPostProcessor() {
			@Override
			public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
				if (!beanFactory.containsBeanDefinition("entityManagerFactory")) {
					return;
				}

				BeanDefinition beanDefinition = beanFactory.getBeanDefinition("entityManagerFactory");
				Set<String> dependencies = new LinkedHashSet<>();
				String[] existingDependencies = beanDefinition.getDependsOn();
				if (existingDependencies != null) {
					dependencies.addAll(Set.of(existingDependencies));
				}
				dependencies.add("sqlServerConnectionVerifier");
				beanDefinition.setDependsOn(dependencies.toArray(String[]::new));
			}
		};
	}
}

package com.option.refit;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@ConfigurationPropertiesScan
@EnableScheduling
@EnableJpaAuditing
@SpringBootApplication
public class RefitApplication {
	public static void main(String[] args) {
		// 서버 환경과 상관없이 시간을 한국 시간으로 고정 (LocalDateTime.now, createdAt 등)
		TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
		SpringApplication.run(RefitApplication.class, args);
	}

}

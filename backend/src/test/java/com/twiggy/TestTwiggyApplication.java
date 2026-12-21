package com.twiggy;

import org.springframework.boot.SpringApplication;

public class TestTwiggyApplication {

	public static void main(String[] args) {
		SpringApplication.from(TwiggyApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}

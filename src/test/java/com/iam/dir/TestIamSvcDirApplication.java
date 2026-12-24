package com.iam.dir;

import org.springframework.boot.SpringApplication;

/** Runs the app against a throwaway Postgres container: ./gradlew bootTestRun (needs Docker and IDP_TO_DIRECTORY_KEY). */
public class TestIamSvcDirApplication {

	public static void main(String[] args) {
		SpringApplication.from(IamSvcDirApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}

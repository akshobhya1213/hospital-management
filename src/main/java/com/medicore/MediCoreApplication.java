package com.medicore;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;
@SpringBootApplication @EnableCaching @EnableScheduling
public class MediCoreApplication {
 public static void main(String[] args){ SpringApplication.run(MediCoreApplication.class,args); }
}

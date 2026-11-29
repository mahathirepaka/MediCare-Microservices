package com.medicare.records;
import org.springframework.boot.SpringApplication; import org.springframework.boot.autoconfigure.SpringBootApplication; import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
@SpringBootApplication @EnableDiscoveryClient public class MedicalRecordApplication { public static void main(String[] args){SpringApplication.run(MedicalRecordApplication.class,args);} }

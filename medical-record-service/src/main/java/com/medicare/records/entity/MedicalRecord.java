package com.medicare.records.entity;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="medical_records") public class MedicalRecord {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=320) private String ownerEmail;
 @Column(nullable=false,length=180) private String originalName;
 @Column(nullable=false,length=120) private String storedName;
 @Column(nullable=false,length=100) private String contentType;
 @Column(nullable=false) private long sizeBytes;
 @Column(nullable=false) private Instant uploadedAt=Instant.now();
 public Long getId(){return id;} public String getOwnerEmail(){return ownerEmail;} public void setOwnerEmail(String v){ownerEmail=v;}
 public String getOriginalName(){return originalName;} public void setOriginalName(String v){originalName=v;}
 public String getStoredName(){return storedName;} public void setStoredName(String v){storedName=v;}
 public String getContentType(){return contentType;} public void setContentType(String v){contentType=v;}
 public long getSizeBytes(){return sizeBytes;} public void setSizeBytes(long v){sizeBytes=v;} public Instant getUploadedAt(){return uploadedAt;}
}

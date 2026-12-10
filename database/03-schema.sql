-- Optional empty-schema setup for a selected MySQL 8 database.
-- Hibernate can also create these tables on the first run. No sample data is inserted.

CREATE TABLE IF NOT EXISTS `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `email` varchar(254) NOT NULL,
  `name` varchar(100) NOT NULL,
  `password_hash` varchar(100) NOT NULL,
  `timezone` varchar(80) NOT NULL,
  `weekly_goal` int DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6dotkott2kjsp8vw4d0m25fb7` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `resumes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `content_type` varchar(100) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `label` varchar(100) NOT NULL,
  `original_filename` varchar(200) NOT NULL,
  `size_bytes` bigint NOT NULL,
  `storage_key` varchar(80) NOT NULL,
  `version_date` date DEFAULT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK4oklx39ev98u4outpu2dy8oqh` (`storage_key`),
  KEY `FK340nuaivxiy99hslr3sdydfvv` (`user_id`),
  CONSTRAINT `FK340nuaivxiy99hslr3sdydfvv` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `applications` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `applied_date` date NOT NULL,
  `company` varchar(150) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `expected_salary` decimal(14,2) DEFAULT NULL,
  `follow_up_completed` bit(1) NOT NULL,
  `follow_up_date` date DEFAULT NULL,
  `jd_text` longtext,
  `job_url` varchar(1000) DEFAULT NULL,
  `location` varchar(180) DEFAULT NULL,
  `notes` longtext,
  `referral_contact` varchar(200) DEFAULT NULL,
  `referral_name` varchar(150) DEFAULT NULL,
  `role` varchar(150) NOT NULL,
  `source` enum('CAMPUS','COMPANY_WEBSITE','LINKEDIN','OTHER','REFERRAL') NOT NULL,
  `status` enum('ACCEPTED','APPLIED','ASSESSMENT','HR_INTERVIEW','OFFER_RECEIVED','REJECTED','SHORTLISTED','TECHNICAL_INTERVIEW','WITHDRAWN') NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `user_id` bigint NOT NULL,
  `resume_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_app_owner_status` (`user_id`,`status`),
  KEY `ix_app_owner_date` (`user_id`,`applied_date`),
  KEY `FKbhnfs5wwy14wdm2f1wam8qkhf` (`resume_id`),
  CONSTRAINT `FKbhnfs5wwy14wdm2f1wam8qkhf` FOREIGN KEY (`resume_id`) REFERENCES `resumes` (`id`),
  CONSTRAINT `FKfsfqljedcla632u568jl5qf3w` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `status_history` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `changed_at` datetime(6) NOT NULL,
  `new_status` enum('ACCEPTED','APPLIED','ASSESSMENT','HR_INTERVIEW','OFFER_RECEIVED','REJECTED','SHORTLISTED','TECHNICAL_INTERVIEW','WITHDRAWN') NOT NULL,
  `note` varchar(2000) DEFAULT NULL,
  `previous_status` enum('ACCEPTED','APPLIED','ASSESSMENT','HR_INTERVIEW','OFFER_RECEIVED','REJECTED','SHORTLISTED','TECHNICAL_INTERVIEW','WITHDRAWN') DEFAULT NULL,
  `application_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_history_app_date` (`application_id`,`changed_at`),
  CONSTRAINT `FKmliw9631o4ol9eetr1r8l2hs2` FOREIGN KEY (`application_id`) REFERENCES `applications` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `interviews` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `feedback` longtext,
  `meeting_link_or_location` varchar(1000) DEFAULT NULL,
  `mode` enum('IN_PERSON','ONLINE','PHONE') NOT NULL,
  `preparation_notes` longtext,
  `round_name` varchar(120) NOT NULL,
  `scheduled_at` datetime(6) NOT NULL,
  `state` enum('CANCELLED','COMPLETED','SCHEDULED') NOT NULL,
  `application_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_interview_app` (`application_id`),
  KEY `ix_interview_time` (`scheduled_at`),
  CONSTRAINT `FKok2bail5ls3jjbjgl5c6nt620` FOREIGN KEY (`application_id`) REFERENCES `applications` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `interview_questions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `answer` longtext,
  `created_at` datetime(6) NOT NULL,
  `feedback` longtext,
  `improvement_notes` longtext,
  `improvement_topic` varchar(120) DEFAULT NULL,
  `question` varchar(8000) NOT NULL,
  `topic` varchar(120) NOT NULL,
  `interview_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK3dw8ec8nqxk4sv9gup5pk9sqs` (`interview_id`),
  CONSTRAINT `FK3dw8ec8nqxk4sv9gup5pk9sqs` FOREIGN KEY (`interview_id`) REFERENCES `interviews` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `referrals` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company` varchar(150) NOT NULL,
  `contact_date` date NOT NULL,
  `contact_details` varchar(200) DEFAULT NULL,
  `contact_name` varchar(150) NOT NULL,
  `follow_up_date` date DEFAULT NULL,
  `notes` longtext,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKfwkm1id8x0tg6krip9kcpq18u` (`user_id`),
  CONSTRAINT `FKfwkm1id8x0tg6krip9kcpq18u` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `offers` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `currency` varchar(3) NOT NULL,
  `employment_type` varchar(80) DEFAULT NULL,
  `joining_date` date DEFAULT NULL,
  `location` varchar(180) DEFAULT NULL,
  `notes` longtext,
  `salary_annual` decimal(14,2) DEFAULT NULL,
  `application_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKhj817lidvjyh8tdemki8j4ps1` (`application_id`),
  CONSTRAINT `FKhj817lidvjyh8tdemki8j4ps1` FOREIGN KEY (`application_id`) REFERENCES `applications` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Creates the empty database the API connects to (used by the db-init container in docker-compose.yml).
-- Tables are created by Hibernate on first start (spring.jpa.hibernate.ddl-auto=update).
IF DB_ID(N'contactsdb') IS NULL
    CREATE DATABASE contactsdb;

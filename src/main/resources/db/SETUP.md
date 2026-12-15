# TMS (Beta) database setup

Install and start MySQL Server 8.4 separately, or obtain access to a database on an existing MySQL 8.4 server. The Windows installer includes Java, JavaFX and the JDBC driver.

## New installation

1. Using your MySQL administrator, create an empty schema and an application account. Replace the sample password.

       CREATE DATABASE tms CHARACTER SET utf8mb4;
       CREATE USER 'tms_app'@'127.0.0.1' IDENTIFIED BY 'REPLACE_WITH_A_STRONG_PASSWORD';
       GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
           ON tms.* TO 'tms_app'@'127.0.0.1';

2. Copy database.properties.example to %LOCALAPPDATA%\TMS\database.properties and enter your own MySQL connection details. If your password contains a backslash, write it as two backslashes in this file. Keep the configuration private.
3. Open TMS (Beta) and sign in as admin with password admin123. On first sign-in, TMS creates the schema structures, role references and the Beta administrator. It does not create business data until you accept demo generation. Use these shared Beta credentials on an isolated evaluation database.
4. Choose demo generation or an empty database. Administrators can generate, delete or regenerate the sample data later from Account Settings.

## Existing installations

Back up your database, keep your existing credentials, and apply only missing migrations. Apply 003-demo-management.sql if your application account has normal data privileges only. New databases initialize automatically when granted the schema permissions above; database administrators can also run schema.sql and migrations 001, 002 and 003 in that order. The app never replaces existing administrator credentials.

Demo rows are tracked by their database IDs. The UI marks sample records. If a real record depends on sample data, cleanup is rolled back. Remove or reassign that relationship before retrying. No invoice entity is present in this version.

Uninstalling the Windows application preserves MySQL, data and the private connection configuration.
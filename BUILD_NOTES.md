# Build and verification notes

This package was assembled from the latest integrated MediCare ZIP and retains the existing source tree. New modules and changes are included, but the packaging environment does not have Maven installed, so a complete Maven compile/test run could not be performed here. Run `mvn -f pom.xml` only if a root aggregator POM exists; otherwise build each module from its folder with `mvn clean test`. Start with the database-backed services after setting DB credentials. Review FEATURE_STATUS.md before presenting claims about completion.

Suggested validation order: Eureka → Auth → Doctor → Appointment → Billing → Queue → AI → Medical Records → Notifications → Analytics → Gateway. Then test each route through port 8080. Gateway JWT_SECRET and Auth JWT_SECRET must be identical and at least 32 UTF-8 bytes.

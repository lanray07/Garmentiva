-- No public binding route. Provision only independently reviewed pilot identities.
CREATE TABLE customer_bindings (
  environment TEXT NOT NULL CHECK(environment IN ('sandbox','lat','production')),
  account TEXT NOT NULL,
  customer TEXT NOT NULL,
  PRIMARY KEY(environment, account), UNIQUE(environment, customer)
);
CREATE TRIGGER immutable_customer_binding BEFORE UPDATE ON customer_bindings
BEGIN SELECT RAISE(ABORT, 'Reviewed binding is immutable'); END;

-- Grant and fulfilment outbox share one atomic record.
CREATE TABLE verified_grants (
  environment TEXT NOT NULL CHECK(environment IN ('sandbox','lat','production')),
  receipt TEXT NOT NULL,
  account TEXT NOT NULL,
  customer TEXT NOT NULL,
  sku TEXT NOT NULL,
  state TEXT NOT NULL CHECK(state IN ('ACTIVE','REVOKED')),
  verified_at INTEGER NOT NULL,
  acknowledgement TEXT NOT NULL CHECK(acknowledgement IN ('PENDING','CLIENT_REPORTED','CANCELLED')),
  PRIMARY KEY(environment, receipt)
);
CREATE INDEX grants_by_account ON verified_grants(environment,account,verified_at);
CREATE TABLE request_limits (
  environment TEXT NOT NULL, account TEXT NOT NULL,
  bucket INTEGER NOT NULL, count INTEGER NOT NULL,
  PRIMARY KEY(environment,account)
);

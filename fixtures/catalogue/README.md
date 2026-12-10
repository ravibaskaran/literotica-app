# Synthetic catalogue fixtures

`synthetic-catalogue.json` is a compact, visibly synthetic bundle for future
series, author, awards, and public-feedback adapters. It contains valid cases
and deliberately malformed negatives for each category. All canonical links
use the reserved `https://fixture.invalid/` origin. The fictional titles,
authors, awards, ratings, and comments are test data only, not captured site
content. No credentials, cookies, clearance, or private account data are
included.

The Rust host test checks this bundle's fixture shape and stable work identity
only. It does not call or claim to validate any production catalogue adapter.

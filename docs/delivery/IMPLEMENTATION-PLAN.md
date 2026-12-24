# Implementation order

Use [Backlog](BACKLOG.md) for acceptance, [evidence](NATIVE-INTEGRATION-EVIDENCE.md) for authentication decisions and [Handoff](HANDOFF.md) for the next OpenCode run.

| Wave | Stories | Decision |
|---|---|---|
| 1 | NA-01, NA-02, NA-03, NA-04 | Use the existing negative finding unless new provider evidence is supplied. In parallel, fix verification order, transport isolation and removal semantics without enabling login. |
| 2 | NA-05 | Integrate production boundary tests. If fresh identity proof is absent, stop activation here with an exact evidence request. |
| 3 | NA-06 | Implement the shared fresh path only with approved proof. A verified process-only session is the minimum useful milestone. |
| 4 | NA-07, NA-08 | Prioritize A when revalidation is supported. Test B independently, including opt-out. If only fresh proof exists, deliver B for evaluation without waiting for NA-07. |
| 5 | NA-09 | Validate A end to end. Reconcile original acceptance gates using observed results only. |

**Stop at wave 2 with current evidence.** Do not collect credentials or turn on a login flag. Missing restart evidence alone should not block verified session-only sign-in. A blocked identity contract is not permission to replace the product with browser login.

## Release sequence

Keep authentication separate from download changes. DL-01 may proceed independently with owner approval. Run the single-page subset of DL-02 without claiming multi-page acceptance. QA-01/02/03 can proceed independently on identified builds; repeat affected journeys on the final candidate. REL-01 is last. Never transfer a pass between APKs without retesting.

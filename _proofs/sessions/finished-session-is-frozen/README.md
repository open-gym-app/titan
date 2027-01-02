# No set is written after the finish that counted it

## Statement

Take `LogSetUseCase`, `EditSetUseCase`, `DeleteSetUseCase`, `RestoreSetUseCase` or `MarkSetCompletedUseCase`, running at the same time as `FinishSessionUseCase` on the same session. If the finish succeeds, its summary counts exactly the performed sets the session is left with.

## Assumptions

- All six share one `SessionLifecycleLock`, as `SessionUseCaseModule` provides them, in one process.
- `SessionStateRepository.observe` shows the state last written with `update`.

## Proof

The lock is a mutex, and each use case reads the state, reads the sets and writes them inside one `withTransition`. So a set write W and the finish F do not overlap.

- W before F: the writes of W are done when F reads the sets it summarises, and F writes none itself.
- F before W: F leaves the state `Finished`. W reads it first, finds no active session, and fails before any write.

In both cases the sets do not change between the read F summarises and the end of both. ∎

## Check

`SetWriteInterleavingProof` runs each write against a finish in every order their repository calls can interleave in.

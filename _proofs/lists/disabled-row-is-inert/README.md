# A disabled row cannot be deleted

## Statement

While `enabled` is false, `SwipeToDelete` never calls `onDelete`, and offers no accessibility action.

## Assumptions

- `draggable` with `enabled = false` starts no drag. Disabling it during a drag cancels that drag, and calls the `onDragStopped` of the latest composition.

## Proof

`onDelete` is called in two places. One is `onDragStopped`, only under `if (enabled && isThrown)`: a drag cut short by disabling the row reaches it with `enabled` false and deletes nothing. The other is the action, which is set on the row only under `if (enabled)`, so no accessibility service can find it, and the row sets no other. ∎

## Check

`DisabledRowProof` swipes the row and looks for its action, disabled then enabled, then disables it in the middle of a drag.

# A disabled row cannot be deleted

## Statement

While `enabled` is false, `SwipeToDelete` never calls `onDelete`, and offers no accessibility action.

## Assumptions

- `draggable` with `enabled = false` reports no drag, and `onDragStopped` only follows a drag.

## Proof

`onDelete` is called in two places. One is `onDragStopped` of a `draggable` given `enabled`, which reports nothing while it is false. The other is the action, which is set on the row only under `if (enabled)`, so no accessibility service can find it, and the row sets no other. ∎

## Check

`DisabledRowProof` swipes the row and looks for its action, disabled then enabled.

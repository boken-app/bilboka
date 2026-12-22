# Chat bot

Transport-agnostic: replies go through the `BotMessenger` interface, implemented in `bilboka-messenger-integration`.

- Messages must be processed one at a time, in order: conversations aren't thread-safe. `IncomingMessageQueue` in `bilboka-messenger-integration` ensures this, after the webhook has already answered Facebook.
- A new command must be added to `MessageBot.commands`. An ongoing dialog (claim) gets the message first; otherwise the first matching command wins, so order matters.
- Commands extend `CarBookCommand` (requires a registered user) or `GeneralChatCommand` (anyone). `MessageBot` checks this against `conversation.user`, so commands don't need `UserService` for it. Reuse the patterns in `RegexCheatSheet.kt` in `isMatch`, and match keywords as whole words with `keywords(...)` or `WORD_START`/`WORD_END` (Java's `\b` doesn't treat æøå as letters). Add new commands to `CommandRoutingTest`.
- Commands already run inside a database transaction, opened by `MessageBot.processMessage`. Always reply through `Conversation`: it queues replies and sends them after commit. If a command fails, the transaction is rolled back and the conversation, with its queued replies, is discarded.
- Multi-step dialogs: `conversation.claim(this, state)` sends the next message to this command regardless of matching. Fetch the state with `conversation.withdrawClaim<State>(this)`. To ask for several values in sequence, use `DataCollectingChatState` and `askForNext`.
- To support "angre", implement `Undoable<T>` and call `conversation.setUndoable(...)`.
- Keep IDs, not entities, in anything stored until the next message (dialog state and undo), and load the entity when it's needed. `conversation.user` is loaded again for every message.
- For errors the user should see, throw `ImpossibleChatActionException` (or `ImpossibleBilbokaActionException` from core). `MessageBot` turns them into replies.
- Update the help text in `Helper.kt` when adding a command users should know about.
- Unit tests of commands extend `AbstractMessageBotTest`.

# Agyu’s story and mission flow

The Highland Pact gave the village safe passage in exchange for tending the spring, river, and mountain watch. When the village lets its duties slip, the watchfires go out and the forest road closes. Agyu reads the old terms, hears what each warden needs, and brings their terms to the Elder.

| Chapter | Player action | Saved milestone |
| --- | --- | --- |
| 1. Meet the Elder | Talk to the Elder and finish the Main Story conversation. The map tracks the Elder as he moves. | `elder-briefing` |
| 2. Read the River Stone | Follow the river east, approach the stone on the dry bank, and confirm the inscription. Esc leaves it unread. | `river-stone` |
| 3. Face Bugta | Enter the Kitanglad portal and defeat the shield-bearing warden. He asks the village to rebuild the spring. | `tank` |
| 4. Face Baylan | Enter the Pulangi portal and defeat the lantern caster. She asks the village to leave room for the river. | `mage` |
| 5. Face Bagani | Enter the Kalatungan portal and defeat the fastest warden. He offers to reopen the pass if the village shares the watch. | `fighter` |
| 6. Report to the Elder | Deliver the wardens’ terms and renew the Highland Pact. The ending offers free exploration. | `forest` |

The tracker recommends Bugta, Baylan, then Bagani. Clearing a later warden early still counts. The ending requires the briefing, the inscription, all three first clears, and the closing conversation. Rematches rotate temporary minions and keep the first-clear milestones. The side quests and smith upgrades are optional. [Boss guide](BOSSES.md)

## Follow progress through the code

1. `GamePanel.interact` routes E to the Elder, River Stone, or another nearby interaction.
2. `VillageDialogue` advances the scenes. `MainStory.INSCRIPTION` supplies the River Stone text.
3. `GamePanel.processEvents` consumes the first-defeat events and awards their loot.
4. `QuestLog.finish` checks prerequisites and records each completion once.
5. `MainStory.current` selects the unfinished chapter used by the HUD, Map, and journal.
6. `JourneySave` stores the quest bits, first-clear state, dialogue history flags, and player checkpoint.

[Exact method links](FUNCTION_INDEX.md) · [Quest prerequisites](../src/dsa/QuestLog.java) · [Story text](../src/app/MainStory.java)

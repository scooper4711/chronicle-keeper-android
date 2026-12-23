package io.github.scooper4711.chroniclekeeper.record.store

/**
 * The user's files as 0.1.2 saved them for a session whose number paizo.com writes with commas, which read as 0
 * (Apple #116): everything Sample Hero kept for it under "777#0", the correction under both its names, and Sample
 * Friend's purchase linked to its sheet. Pinned as text, so the test doesn't build them through today's functions.
 */
object NumberedSessionFiles {
    val SETTINGS = """
        {
            "format": 1,
            "content": {
                "123456-2001": {
                    "defaultTrack": "normal",
                    "startingLevel": 1,
                    "overrides": {
                        "777#0": {
                            "track": "slow"
                        },
                        "777#0#Sample Hero": {
                            "track": "slow"
                        }
                    },
                    "notes": "",
                    "portraitFileName": "",
                    "characterSheetLink": ""
                }
            }
        }
    """.trimIndent()

    val WEALTH = """
        {
            "format": 1,
            "content": {
                "123456-2001": {
                    "earned": {
                        "777#0": 900
                    },
                    "purchases": {
                        "potion": {
                            "id": "potion",
                            "itemID": "",
                            "name": "Potion",
                            "level": 0,
                            "rarity": "common",
                            "unitPrice": 50,
                            "quantity": 1,
                            "boughtAfter": "777#0",
                            "addedAt": "0001-01-01T00:00:00Z"
                        }
                    },
                    "sheetReadings": {
                        "777#0": {
                            "code": "6-05",
                            "xp": 4.0,
                            "funds": 900,
                            "source": "typed",
                            "clearedWarnings": []
                        }
                    },
                    "replays": {
                        "777#0": true
                    }
                },
                "123456-2002": {
                    "earned": {},
                    "purchases": {
                        "wand": {
                            "id": "wand",
                            "itemID": "",
                            "name": "Wand",
                            "level": 0,
                            "rarity": "common",
                            "unitPrice": 300,
                            "quantity": 1,
                            "boughtAfter": "",
                            "addedAt": "0001-01-01T00:00:00Z",
                            "accessLink": {
                                "kind": "chronicle",
                                "sourceID": "123456-2001/777#0",
                                "sourceName": "#6-05: Sample Scenario 5",
                                "characterName": "Sample Hero"
                            }
                        }
                    },
                    "sheetReadings": {},
                    "replays": {}
                }
            }
        }
    """.trimIndent()

    /** Files with nothing kept, as after a Keep whose settings couldn't be saved. */
    const val EMPTY = """{"format": 1, "content": {}}"""
}

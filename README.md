# All You Can Word

![All You Can Word](fulllogo.png)

Wordle, but the buffet never closes.

You know that one fancy newspaper puzzle that shows up once a day, looks at you like a disappointed librarian, and then slams the door until tomorrow? This is the opposite of that. This is the all-you-can-eat shrimp of five-letter words. You finish one. You start another. The plate refills itself. Somewhere a calendar is crying.

Play on a phone. Play on a tablet. Play on the TV with a remote, from the couch, like a tiny lexicographer king. Play in the browser if the couch is theoretical.

There is no daily lock. There is no "come back tomorrow." Tomorrow is a myth invented by people who only own one word.

## What even is this

Guess the secret 5-letter word in 6 tries.

- Green: correct letter, correct seat. Please remain seated.
- Yellow: correct letter, wrong seat. It is in the building. It is not at your table.
- Gray: this letter did not RSVP.

English and Spanish. Common words by default, Hard mode if you enjoy suffering with extra steps. Spanish keeps Ñ, because Ñ did nothing wrong, and throws the accent marks overboard.

Streaks exist. Stats exist. Your dignity is optional.

## The words, which are the important part

Every secret word and every legal guess comes from lists we generated ourselves and parked in `shared/words/`. We did not scrape the newspaper. We did not photocopy the Royal Spanish Academy and hope nobody noticed.

- English: [SCOWL 2020.12.07](https://wordlist.aspell.net/) plus AGID, so plurals and past tenses can visit as guesses without becoming the secret celebrity.
- Spanish: [RLA-ES v2.9](https://github.com/sbosio/rla-es), expanded with Hunspell `unmunch`, which is a real command and not a spell.
- Common vs Hard Spanish: [wordfreq](https://github.com/rspeer/wordfreq) 3.1.1, because "is this a word people actually say" is a personality trait.

Rebuild the lists if you enjoy watching a script eat dictionaries:

```bash
python3 -m pip install -r tools/requirements.txt
python3 tools/build_wordlists.py
```

`unmunch` from Hunspell must be on `PATH`. If it is not, the Spanish words will unionize.

## Play in a browser, locally, like a raccoon with Docker

Port 8080 is often already holding a meeting, so Compose puts the buffet on 8088:

```bash
docker compose up --build
```

Then open [http://localhost:8088](http://localhost:8088) and type CRANE like everybody else. We will not judge. We will judge a little.

The published image is `alexiscaspell/allyoucanword`, for when localhost is not dramatic enough.

## Android, including the television that judges your posture

```bash
cd android
./gradlew :app:assemblePhoneDebug :app:assembleTvDebug
```

Phone and tablet get the phone APK. The TV gets its own APK, a D-pad, and the leanback launcher, because typing WORD with a remote is a sport.

## Tests, for people who floss

```bash
cd web && npm test
cd android && ./gradlew :app:testPhoneDebugUnitTest :app:testTvDebugUnitTest
```

If a test fails, a letter went to the wrong party.

## The robot that ships the buffet

Push to `main` and the pipeline puts on a tiny chef hat:

1. It looks at the commits since the last `v*.*.*` tag and invents the next SemVer, like a fortune cookie with opinions.
2. In parallel, it builds `alexiscaspell/allyoucanword:<version>` plus `:latest`, and cooks the phone and TV APKs.
3. It tags the commit and staples the APKs to the GitHub Release, so humans can download them without performing a Gradle ritual.

Secrets the robot expects in the GitHub repo:

- `DOCKERHUB_USERNAME`
- `DOCKERHUB_TOKEN`
- optional, if you want signed APKs instead of debug ones: `ANDROID_KEYSTORE` (base64), `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`

## A word of warning

This game will not make you better at small talk. It will make you say "is ADIEU still legal" at dinner. That is the deal.

Now go. The words are unlimited. Your guesses are not. That is comedy.

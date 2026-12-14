# Frontend: the web screens

The screens of the RONSM Academic Learning Platform, built from the approved Stitch design (70 screens). They
call the REST API of this repository. Plain HTML, the design's Tailwind classes and JavaScript modules. No build
step and no packages: Node 18 or later is all it needs.

## Run it

1. Start the REST API (see the [main README](../README.md#run-the-api)). It listens on port 8080.
2. Start the screens:

   ```bash
   cd frontend
   npm start                                    # http://localhost:3000
   PORT=4000 RONSM_API_URL=http://localhost:18080 npm start   # other ports
   ```

3. Open http://localhost:3000. It opens the student sign-in. Staff sign in on "Administrative Sign In" with
   the first administrator set by `PLATFORM_SETUP_ADMINISTRATOR_CONTACT` and `…_PASSWORD`.

`server.js` serves `src/` and passes every `/api/…` request to the REST API, so both share one origin and the
API needs no CORS settings. The screens load Tailwind and the fonts from their CDNs, so the browser needs internet.

## Test it

```bash
cd frontend
npm test          # node --test: 528 tests, a few seconds, no browser needed
```

## What works, and what is still a design

[docs/screens.md](docs/screens.md) lists all 70 screens, each with its SRS references and state.

- **Live** (they call the API): 64 of the 70.
  - Accounts: sign-in, registration, forgotten password, My Account, Edit Profile, Change Password,
    Administrator Profile, User Management (every user, deletion requests and roles) and User Details.
  - Curriculum: subjects and topics.
  - Content: every catalogue and details page (with Save for Later), Lesson Transcript, Downloadable Materials, and the staff screens to add, edit, review, publish, archive and
    manage content.
  - Payments: Purchase Confirmation, Payment Processing, Successful, Failed and Cancelled, Purchase History, and
    the administrators' Transactions, Transaction Details, Purchases and Pricing. Until a provider is chosen the
    test provider stands in for it (A-38).
  - Learning: Student Dashboard, My Library, Favourite Lessons, Learning Progress, the Video Lesson Player, My
    Downloads and Download Details. Copies kept for offline use live in the browser, and a service worker keeps
    the pages opened, so they open without a connection (A-39).
  - Support: Help and Support, Support Requests and Feedback Management.

  Every screen's top bar shows the signed-in user.
- **Design**: the other 6 screens (Notifications and the platform screens). They show the
  approved layout with a "Preview" notice. Their tables are empty rather than filled with sample rows. Each
  becomes live when its module gets endpoints.

The design's sample data was removed wherever the screen allows it:

- sample people, unread counts and levels;
- pre-filled passwords and codes;
- table rows;
- hotlinked sample photos.

What is left is the sample titles on the cards of design screens (lessons, guides, papers). They stay under
the preview notice until those modules are connected. The admin sign-in lost its "2FA code" field:
the SRS asks for secure sign-in but no second factor, and the API has none.

Still to do, because the API has no endpoint for it yet:

- education level and subjects on the profile setup and Edit Profile screens (needs a curriculum endpoint);
- change password while signed in;
- a list of all users for administrators;
- notification preferences.

## How it is built

The same rules as the backend ([docs/architecture.md](../docs/architecture.md#the-web-screens-frontend)):

```
src/
├── shared/                    used by every module; depends on no module
│   ├── http.js                adapter: the one place that calls the REST API (bearer token, problem details)
│   ├── session.js             adapter: the signed-in session, kept in localStorage until it expires
│   ├── errors.js
│   └── ui/                    screen paths, the form helper, the side menu, Tailwind config, logo
├── accounts/                  one folder per business module, as in the backend
│   ├── application/           use cases: authentication, profile, user administration (no browser, no HTTP)
│   ├── infrastructure/        accounts-api.js: the port the use cases call, over shared/http.js
│   ├── ui/                    screen binders, and accounts.js, the composition root every screen loads
│   └── pages/<screen>/        the screens of this module
├── content/  learning/  commerce/  curriculum/  support/  notifications/  platform/
│   └── pages/<screen>/        their screens, design only until their endpoints exist
```

Dependencies point inwards: `pages → ui → application → port ← infrastructure`. The use cases take their
ports as parameters, so they are tested with fakes. The screen binders take the page's elements, so they are
tested against a small fake DOM (`test/dom.js`). `test/architecture.test.js` checks these rules:

- no module imports another;
- use cases never touch the browser or HTTP;
- screens hold no inline scripts;
- every link points at a file that exists;
- account forms use POST;
- every screen is traced to the SRS.

Values from the API are always set as text, never as HTML.

### Adding a module's screens

When a module gets REST endpoints, for example `content`:

1. Write the tests first: `test/content/…`, with a fake API port, as in `test/accounts/`.
2. Add `src/content/application/` (use cases), `src/content/infrastructure/content-api.js` (the endpoints),
   and `src/content/ui/` (binders, plus a `content.js` composition root).
3. In the module's screens, replace the sample content with `data-…` hooks, remove the preview notice, load
   `content.js`, and set the screen to Live in `docs/screens.md`.

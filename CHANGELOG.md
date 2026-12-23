## [0.5.1](https://github.com/joutio/joutio-matchmaking/compare/v0.5.0...v0.5.1) (2026-12-23)

### Bug Fixes

* **deps:** pin the final domain releases ([2c62b16](https://github.com/joutio/joutio-matchmaking/commit/2c62b167c03ddb99244ac5983bc52d2e9b531721))

## [0.5.0](https://github.com/joutio/joutio-matchmaking/compare/v0.4.5...v0.5.0) (2026-12-23)

### ⚠ BREAKING CHANGES

* domain contracts reshaped for the BFF screens; schema reset (V1 only).

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01SY4koa9iWd37JKs7uutTNQ

### Features

* judge rooms, challenges and searches in the service and serve their reads ([6ca1d7e](https://github.com/joutio/joutio-matchmaking/commit/6ca1d7eda0c0259696f192e7d0b1768af7cfb351))

## [0.4.5](https://github.com/joutio/joutio-matchmaking/compare/v0.4.4...v0.4.5) (2026-12-15)

### Bug Fixes

* **deps:** bump joutio-parent to 0.8.1 ([a810ec2](https://github.com/joutio/joutio-matchmaking/commit/a810ec2111fe3aa73df3c3f59f65e5a2b2a0991e))

## [0.4.4](https://github.com/joutio/joutio-matchmaking/compare/v0.4.3...v0.4.4) (2026-12-15)

### Bug Fixes

* **deps:** bump joutio-parent to 0.8.0 ([dc156ca](https://github.com/joutio/joutio-matchmaking/commit/dc156ca0bd136fbe51103fabe24de72f6545cc8e))

## [0.4.3](https://github.com/joutio/joutio-matchmaking/compare/v0.4.2...v0.4.3) (2026-12-15)

### Bug Fixes

* **matchmaking:** pin published domain contracts ([3132cd0](https://github.com/joutio/joutio-matchmaking/commit/3132cd0e91ec95cf740f094729d9bfbbb5682bc0))

## [0.4.2](https://github.com/joutio/joutio-matchmaking/compare/v0.4.1...v0.4.2) (2026-12-15)

### Bug Fixes

* **matchmaking:** schedule pool retries by interval and record wait buckets ([7fdf42f](https://github.com/joutio/joutio-matchmaking/commit/7fdf42f6c18b13f7f9e244e27f30f1b1a50892d0))

## [0.4.1](https://github.com/joutio/joutio-matchmaking/compare/v0.4.0...v0.4.1) (2026-12-14)

### Bug Fixes

* **matchmaking:** avoid claim conflicts when retrying pool search ([d4b9cb7](https://github.com/joutio/joutio-matchmaking/commit/d4b9cb7a421883ddc633dc59c6c2ec5d32ce48bf))

## [0.4.0](https://github.com/joutio/joutio-matchmaking/compare/v0.3.0...v0.4.0) (2026-12-14)

### Features

* **matchmaking:** retry pool search and fix room id collision ([6a538d7](https://github.com/joutio/joutio-matchmaking/commit/6a538d7e6c43f3fd8514c4088f885b4440472acd))

## [0.3.0](https://github.com/joutio/joutio-matchmaking/compare/v0.2.0...v0.3.0) (2026-12-10)

### ⚠ BREAKING CHANGES

* **matchmaking:** live query updates carry the query record; the read-only event types are removed.

### Features

* **matchmaking:** emit the room and matchmaking values to their live queries ([2bb8720](https://github.com/joutio/joutio-matchmaking/commit/2bb8720f04eb04d70980a8751804cc60357897a9))

## [0.2.0](https://github.com/joutio/joutio-matchmaking/compare/v0.1.1...v0.2.0) (2026-12-09)

### ⚠ BREAKING CHANGES

* **matchmaking:** publish the typed room and search contracts

### Features

* **matchmaking:** publish the typed room and search contracts ([71846e0](https://github.com/joutio/joutio-matchmaking/commit/71846e00a2f1102c89cfef73b27a13107bc33c13))

## [0.1.1](https://github.com/joutio/joutio-matchmaking/compare/v0.1.0...v0.1.1) (2026-12-08)

### Bug Fixes

* **deps:** pin the published domain contracts ([1dd3617](https://github.com/joutio/joutio-matchmaking/commit/1dd3617d58f49cf9c34da043ebc77c5aacbfec19))

## [0.1.0](https://github.com/joutio/joutio-matchmaking/compare/v0.0.3...v0.1.0) (2026-12-03)

### ⚠ BREAKING CHANGES

* **matchmaking:** RoomResponse, RoomsByPlayer*Response, GetRoomById,
GetMyOpenRooms, GetRoomEventsQuery, GetMatchmakingEventsQuery and
GetMatchmakingByIdQuery are removed, along with the matchmaking-live local
group, the event store ports and the rooms_by_player_version table.

### Features

* **matchmaking:** serve the room and ticket records and their domain events ([9e29837](https://github.com/joutio/joutio-matchmaking/commit/9e2983738e641ff62b556e1e36f1df1621284c3c))

## [0.0.3](https://github.com/joutio/joutio-matchmaking/compare/v0.0.2...v0.0.3) (2026-12-03)

### Performance Improvements

* **deps:** bump joutio-parent to 0.0.3 ([c18f3eb](https://github.com/joutio/joutio-matchmaking/commit/c18f3eb31dd01a3d503c74cf3b44caf4ecf68fb3))

## [0.0.2](https://github.com/joutio/joutio-matchmaking/compare/v0.0.1...v0.0.2) (2026-12-03)

### Bug Fixes

* **deps:** bump joutio-parent to 0.0.2 ([3b4f940](https://github.com/joutio/joutio-matchmaking/commit/3b4f940c015dfbe940d79e16bfd0d135acd5ea12))

## [0.0.1](https://github.com/joutio/joutio-matchmaking/compare/v0.0.0...v0.0.1) (2026-12-02)

### Bug Fixes

* first release ([7267a17](https://github.com/joutio/joutio-matchmaking/commit/7267a176768aa1f8ba240d9a9e9d2b34103d9a40))

## [0.0.1](https://github.com/joutio/joutio-matchmaking/compare/v0.0.0...v0.0.1) (2026-12-02)

### Bug Fixes

* first release ([7267a17](https://github.com/joutio/joutio-matchmaking/commit/7267a176768aa1f8ba240d9a9e9d2b34103d9a40))

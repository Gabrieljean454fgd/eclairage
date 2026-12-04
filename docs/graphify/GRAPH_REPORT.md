# Graph Report - eclairage  (2026-12-04)

## Corpus Check
- cluster-only mode — file stats not available

## Summary
- 2978 nodes · 8651 edges · 170 communities (82 shown, 88 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 78 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `1b13cc6c`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Community 0
- Community 1
- Community 2
- Community 3
- Community 4
- Community 5
- Community 6
- Community 7
- Community 8
- Community 9
- Community 10
- Community 11
- Community 12
- Community 13
- Community 14
- Community 15
- Community 16
- Community 17
- Community 18
- Community 19
- Community 20
- Community 21
- Community 22
- Community 23
- Community 24
- Community 25
- Community 26
- Community 27
- Community 28
- Community 29
- Community 30
- Community 31
- Community 32
- Community 33
- Community 34
- Community 35
- Community 36
- Community 37
- Community 38
- Community 39
- Community 40
- Community 41
- Community 42
- Community 43
- Community 44
- Community 45
- Community 46
- Community 47
- Community 48
- Community 49
- Community 50
- Community 51
- Community 52
- Community 53
- Community 54
- Community 55
- Community 56
- Community 57
- Community 58
- Community 59
- Community 60
- Community 61
- Community 62
- Community 63
- Community 64
- Community 65
- Community 66
- Community 67
- Community 68
- Community 69
- Community 70
- Community 71
- Community 72
- Community 73
- Community 74
- Community 75
- Community 76
- Community 77
- Community 78
- Community 79
- Community 80
- Community 81
- Community 82
- Community 83
- Community 84
- Community 86
- Community 87
- Community 88
- Community 89
- Community 90
- Community 91
- Community 92
- Community 93
- Community 94
- Community 95
- Community 96
- Community 97
- Community 98
- Community 99
- Community 100
- Community 101
- Community 102
- Community 103
- Community 104
- Community 105
- Community 106
- Community 107
- Community 108
- Community 109
- Community 111
- Community 112
- Community 113
- Community 114
- Community 115
- Community 116
- Community 117
- Community 118
- Community 119
- Community 120
- Community 121
- Community 122
- Community 123
- Community 124
- Community 125
- Community 126
- Community 127
- Community 128
- Community 129
- Community 130
- Community 131
- Community 132
- Community 133
- Community 134
- Community 135
- Community 136
- Community 137
- Community 138
- Community 139
- Community 140
- Community 141
- Community 142
- Community 143
- Community 144
- Community 145
- Community 146
- Community 147
- Community 148
- Community 149
- Community 150
- Community 151
- Community 152
- Community 153
- Community 154
- Community 155
- Community 156
- Community 157
- Community 158
- Community 159
- Community 160

## God Nodes (most connected - your core abstractions)
1. `Enu` - 160 edges
2. `V3` - 105 edges
3. `SessionEvent` - 86 edges
4. `LatLon` - 79 edges
5. `BBox` - 79 edges
6. `Vec2` - 75 edges
7. `SurveyEvent` - 62 edges
8. `Stamp` - 58 edges
9. `NearbyMesh` - 57 edges
10. `LocalTangentPlane` - 54 edges

## Surprising Connections (you probably didn't know these)
- `Fix` --references--> `LatLon`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/data/Platform.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `CalibMark` --references--> `Enu`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/geo/Geo.kt
- `ForcibleControlPoint` --references--> `PoseSample`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `ForcibleControlPoint` --references--> `ReferencePoint`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/model/Model.kt
- `ForcibleControlPoint` --references--> `ControlPointCheck`  [EXTRACTED]
  app/src/main/java/app/lumisite/android/SessionController.kt → core/src/main/kotlin/app/lumisite/core/position/CalibrationChecks.kt

## Import Cycles
- None detected.

## Communities (170 total, 88 thin omitted)

### Community 0 - "Community 0"
Cohesion: 0.07
Nodes (49): AimCue, CalibMark, ForcibleControlPoint, LiveState, Relocalizer, Attachment, AudioDetection, CalibrationEvent (+41 more)

### Community 1 - "Community 1"
Cohesion: 0.06
Nodes (8): Frames, GeoJsonFeatures, GeoJsonSeq, GeoJsonSeqWriter, LocalTangentPlane, ReadResult, GeoJsonExportTest, ShapesDetailsTest

### Community 2 - "Community 2"
Cohesion: 0.07
Nodes (23): BarItem(), DrawPanel(), DrawState, EditPanel, EDIT, MOVE, SelectedShape(), SelectedShapeBar() (+15 more)

### Community 3 - "Community 3"
Cohesion: 0.10
Nodes (10): PoseGeometry, TrajectoryCorrector, Segment, Summary, SurveyPositions, Resolved, PoseSample, CalibrationTest (+2 more)

### Community 4 - "Community 4"
Cohesion: 0.10
Nodes (12): SessionJournal, SessionReader, Streams, ImuSample, CaptationJournalTest, JournalExportTest, JournalSegmentsTest, LongExportMain (+4 more)

### Community 5 - "Community 5"
Cohesion: 0.07
Nodes (17): Copied, copy(), displayPath(), mimeOf(), relativePath(), safe(), siteFolder(), write() (+9 more)

### Community 6 - "Community 6"
Cohesion: 0.04
Nodes (5): GpsRecorder, AndroidClock, EndpointDiscoveryCallback, LocationListener, SensorEventListener

### Community 7 - "Community 7"
Cohesion: 0.13
Nodes (14): Calibrator, Enu, ControlPointEvent, LocalObservation, ReferencePoint, TimeBaseAdded, TrackingState, DEGRADED (+6 more)

### Community 8 - "Community 8"
Cohesion: 0.06
Nodes (21): shapeLines(), arrowIcon(), dashedDot(), dot(), FingerPhase, CANCEL, DOWN, MOVE (+13 more)

### Community 9 - "Community 9"
Cohesion: 0.08
Nodes (29): ControlRow, DebugFlags, ActionCell(), CalibratePanel(), CameraFrame(), ControlTable(), ForceOverride(), localUri() (+21 more)

### Community 10 - "Community 10"
Cohesion: 0.12
Nodes (7): AudioSync, NearbyMesh, LastRound, SimPeer, SlaveRecorder, UiState, VisitEnd

### Community 11 - "Community 11"
Cohesion: 0.05
Nodes (21): MainActivity, Screen, Home, Live, NewSite, Settings, SiteDetail, Synchro (+13 more)

### Community 12 - "Community 12"
Cohesion: 0.07
Nodes (9): envelope(), HomeScreen(), setOrigin(), setRect(), setRects(), storageLabel(), TapMode, ORIGIN (+1 more)

### Community 13 - "Community 13"
Cohesion: 0.10
Nodes (11): Heard, Round, ChirpDetection, DeviceSyncLog, IdFrame, Decoded, Heard, SyncPairEstimate (+3 more)

### Community 14 - "Community 14"
Cohesion: 0.08
Nodes (19): LatLon, Wgs84, Ecef, OsmFeature, OsmSelection, Footprint, SiteRects, Handle (+11 more)

### Community 15 - "Community 15"
Cohesion: 0.10
Nodes (7): RecentZone, Repository, ExportResult, ReimportResult, ExportNames, Site, ExportNamesTest

### Community 16 - "Community 16"
Cohesion: 0.09
Nodes (18): ExportEntryRecord, ExportInput, ResumableExport, FilterInputStream, MediaSummary, Progress, Result, Step (+10 more)

### Community 17 - "Community 17"
Cohesion: 0.09
Nodes (9): SupportFromTilt, Support, MUR, PLAFOND, SOL, AddressHistory, SavedAddress, AddressHistoryTest (+1 more)

### Community 18 - "Community 18"
Cohesion: 0.09
Nodes (14): cadastreTileSource(), OnlineTileSourceBase, MapPrefs, OfflineZone, Outcome, SiteTileCache, tileSourceFor(), OnlineTileSourceBase (+6 more)

### Community 19 - "Community 19"
Cohesion: 0.08
Nodes (7): LastDetails, Preset, decodeCodes(), encodeCodes(), LsCatalogPicker(), LsQuickStore, persistedCodes()

### Community 20 - "Community 20"
Cohesion: 0.13
Nodes (26): apply_decisions(), clock_offset_from_chirps(), emitted_chirps_utc(), extract(), families_in(), iso_to_s(), main(), _norm() (+18 more)

### Community 21 - "Community 21"
Cohesion: 0.12
Nodes (12): Aim, Plane, Ray, At, Grazing, Miss, AimResult, Grazing (+4 more)

### Community 22 - "Community 22"
Cohesion: 0.09
Nodes (26): ArFrameRef, ArPoint, label(), PositionMethod, AR_CAMERA, AR_FLOOR_ESTIMATE, AR_LAST_PLANE, AR_PLANE (+18 more)

### Community 23 - "Community 23"
Cohesion: 0.13
Nodes (3): SynchroArchive, SynchroHeader, SynchroArchiveTest

### Community 24 - "Community 24"
Cohesion: 0.13
Nodes (3): Zones, ZoneEventTest, ZonesTest

### Community 25 - "Community 25"
Cohesion: 0.09
Nodes (8): BootInfo, DeviceInfo, DeviceName, Ids, SitePosition, Fix, LocationListener, SettingsScreen()

### Community 26 - "Community 26"
Cohesion: 0.11
Nodes (15): SessionLayout, Camera, BAND, FULL, HIDDEN, Split, Tab, CALIBRATE (+7 more)

### Community 27 - "Community 27"
Cohesion: 0.16
Nodes (4): V3, ArGeometry, PlaneEq, ArGeometryTest

### Community 28 - "Community 28"
Cohesion: 0.11
Nodes (4): Captation, CaptationWriter, SegmentedAppender, NdjsonAppender

### Community 29 - "Community 29"
Cohesion: 0.11
Nodes (8): CalibrationSolver, GnssClassifier, GnssQuality, DEGRADE, FIABLE, INUTILISABLE, GnssThresholds, SolverSettings

### Community 30 - "Community 30"
Cohesion: 0.12
Nodes (11): SensorRecorder, CrsInfo, Device, SessionHeader, Clock, StampFactory, TimeBase, TimeMath (+3 more)

### Community 31 - "Community 31"
Cohesion: 0.15
Nodes (12): DerivedSummary, DerivedSurveyPoint, DxfPreparation, FileEntry, hex(), LoadedExport, SessionExporter, Progress (+4 more)

### Community 32 - "Community 32"
Cohesion: 0.13
Nodes (4): FormatVersions, SessionImporter, ExportZipTest, Format01CompatTest

### Community 33 - "Community 33"
Cohesion: 0.19
Nodes (16): l93_to_lonlat(), dxf_to_features(), feature(), make_package(), make_template(), args(), ins_by_id(), test_alias_one_block_name() (+8 more)

### Community 34 - "Community 34"
Cohesion: 0.13
Nodes (3): OsmClient, Fetched, OsmSnapshot

### Community 36 - "Community 36"
Cohesion: 0.10
Nodes (12): PositionStatus, Source, AR, GPS, MANUAL, NONE, Sketch, PolygonTap (+4 more)

### Community 37 - "Community 37"
Cohesion: 0.12
Nodes (10): lsSymbolDrawable(), pathOf(), LsPrim, Arc, Circle, Line, Poly, Rect (+2 more)

### Community 38 - "Community 38"
Cohesion: 0.11
Nodes (15): SynchroBanner(), SyncDisplay, Banner, Level, ERROR, OK, WAIT, Frame (+7 more)

### Community 40 - "Community 40"
Cohesion: 0.14
Nodes (5): CorrectedPoint, MirrorLedger, GrowingSegmentSimplifier, Simplify, FluiditeTest

### Community 41 - "Community 41"
Cohesion: 0.18
Nodes (6): Similarity2D, Vec2, TwoMarkerRecal, Estimate, Observation, Recalage2ReperesTest

### Community 42 - "Community 42"
Cohesion: 0.15
Nodes (10): Clock, ALIGNED, ALIGNING, NOT_ALIGNED, ClockAlign, ClockSample, MasterMesh, MeshLog (+2 more)

### Community 43 - "Community 43"
Cohesion: 0.08
Nodes (5): AnchorKind, FLAG, GROUP, LUMINAIRE, Mark

### Community 44 - "Community 44"
Cohesion: 0.18
Nodes (5): downloadZone(), TileCachePolicy, TileMath, ZoneDownload, BasemapsTest

### Community 45 - "Community 45"
Cohesion: 0.15
Nodes (8): OsmGuard, Failure, BBOX_TOO_LARGE, OTHER, RATE_LIMITED, TOO_MANY_NODES, OsmHttpException, OsmApiTest

### Community 47 - "Community 47"
Cohesion: 0.22
Nodes (8): PlaneFilter, Desc, Role, FLOOR, FURNITURE, KEPT, TOO_SMALL, PlaneFilterTest

### Community 48 - "Community 48"
Cohesion: 0.10
Nodes (4): cell(), grid(), ruler_h(), ruler_v()

### Community 49 - "Community 49"
Cohesion: 0.17
Nodes (16): _add_annotation(), _attr_values(), DxfOptions, DxfStats, _ensure_attdefs(), generate(), _legend(), _remove_geodata() (+8 more)

### Community 50 - "Community 50"
Cohesion: 0.19
Nodes (3): LsCatalog, LsItem, LsText

### Community 51 - "Community 51"
Cohesion: 0.21
Nodes (20): Capture, CAPTURING, IDLE, STOPPED, MeshMsg, ClockInfo, Hello, Media (+12 more)

### Community 53 - "Community 53"
Cohesion: 0.12
Nodes (3): drawLsGlyph(), LsSymbol(), ToolIcons

### Community 54 - "Community 54"
Cohesion: 0.19
Nodes (11): apply_validated(), collect(), _lonlat(), main(), osm_rings(), _read_pairs(), run(), to_dwg() (+3 more)

### Community 55 - "Community 55"
Cohesion: 0.14
Nodes (3): DragMove, ScreenProjection, DragMoveTest

### Community 57 - "Community 57"
Cohesion: 0.14
Nodes (5): aimState(), ArControls(), ArLabels(), ArReticle(), ArMeasure

### Community 58 - "Community 58"
Cohesion: 0.20
Nodes (6): HubElection, MultiDeviceAlign, ClockModel, Detection, Result, MultiDeviceSyncTest

### Community 59 - "Community 59"
Cohesion: 0.20
Nodes (5): HeardChirp, SensorInventory, SyncPrereq, SyncRoundCalc, SyncRoundTest

### Community 61 - "Community 61"
Cohesion: 0.22
Nodes (4): Ids, Entropy, UuidV7, UuidV7Test

### Community 63 - "Community 63"
Cohesion: 0.15
Nodes (6): nearbyPermissions(), nearbyPermissionsGranted(), nearbyRadioPermissions(), rememberMeshNowNs(), SynchroJournal(), SynchroPeerCard()

### Community 64 - "Community 64"
Cohesion: 0.16
Nodes (9): SyncRole2, CAPTATION_ESCLAVE, SAISIE_MAITRE, SyncService, ForegroundType, CONNECTED_DEVICE, MICROPHONE, Notice (+1 more)

### Community 65 - "Community 65"
Cohesion: 0.18
Nodes (4): Targets, Pose, Sightings, TargetsTest

### Community 66 - "Community 66"
Cohesion: 0.16
Nodes (9): Triangulation, Result, Point, Refused, ANGLE, BASELINE, OUT_OF_RANGE, RAY_GAP (+1 more)

### Community 67 - "Community 67"
Cohesion: 0.22
Nodes (14): append(), bundle(), bundleLocked(), drain(), e(), i(), init(), line() (+6 more)

### Community 68 - "Community 68"
Cohesion: 0.18
Nodes (3): LsCatalogException, LsRecents, LsCatalogTest

### Community 69 - "Community 69"
Cohesion: 0.18
Nodes (8): CalibrationQuality, Grade, Level, BON, INSUFFISANT, MOYEN, Solution, CalibrationControlTest

### Community 70 - "Community 70"
Cohesion: 0.14
Nodes (7): azimuth_to_rotation(), convergence_deg(), fit_similarity(), local_to_lonlat(), Similarity, test_azimuth_reference_on_a_meridian(), test_convergence_and_rotation()

### Community 72 - "Community 72"
Cohesion: 0.27
Nodes (5): CallCapReached, FormPoster, MirrorFetcher, Overpass, OverpassTest

### Community 73 - "Community 73"
Cohesion: 0.28
Nodes (4): ControlPointCheck, Refusal, ControlPoint, FieldAnomaliesTest

### Community 75 - "Community 75"
Cohesion: 0.21
Nodes (4): chirp(), detect_chirps(), read_audio(), test_chirps_found_in_long_recording()

### Community 76 - "Community 76"
Cohesion: 0.13
Nodes (15): with, api-level, arch, disable-animations, distribution, emulator-options, fetch-depth, include-hidden-files (+7 more)

### Community 77 - "Community 77"
Cohesion: 0.26
Nodes (6): alias_map(), _find_root(), load_package(), normalise(), read_geojsonl(), sha256()

### Community 78 - "Community 78"
Cohesion: 0.29
Nodes (6): ArSiteOverlays, Anchor, Kind, FLAG, LUMINAIRE, VisitEvents

### Community 80 - "Community 80"
Cohesion: 0.24
Nodes (4): ControlPointFeatures, Repere, rd(), Releves

### Community 81 - "Community 81"
Cohesion: 0.29
Nodes (7): OsmElements, OsmMember, OsmNode, OsmRelation, OsmWay, parse(), tags()

### Community 89 - "Community 89"
Cohesion: 0.27
Nodes (11): steps, GH_TOKEN, MAESTRO, steps, steps, env, id, if (+3 more)

### Community 93 - "Community 93"
Cohesion: 0.22
Nodes (9): outputs, runs-on, timeout-minutes, apk, apk, n, short, tag (+1 more)

### Community 94 - "Community 94"
Cohesion: 0.22
Nodes (9): publier_sans_maestro, on, push, workflow_dispatch, default, description, type, branches (+1 more)

### Community 97 - "Community 97"
Cohesion: 0.25
Nodes (7): concurrency, cancel-in-progress, group, jobs, name, permissions, contents

### Community 98 - "Community 98"
Cohesion: 0.25
Nodes (8): maestro, needs, runs-on, strategy, timeout-minutes, suite, fail-fast, matrix

### Community 99 - "Community 99"
Cohesion: 0.52
Nodes (6): MasterPanel(), Prerequisites(), SceneActive(), SlavePanel(), SynchroExportBar(), SyncScreen()

### Community 103 - "Community 103"
Cohesion: 0.48
Nodes (6): MAESTRO_CLI_ANALYSIS_NOTIFICATION_DISABLED, MAESTRO_CLI_NO_ANALYTICS, record(), run_scenarios(), run_upgrade_tests(), maestro-ci.sh script

### Community 106 - "Community 106"
Cohesion: 0.33
Nodes (5): LegacyKinds, Target, HEIGHT_OR_TEXT, TEXT_ANNOTATION, UNCLASSIFIED

### Community 108 - "Community 108"
Cohesion: 0.67
Nodes (3): ArPlaneDiagnose, PlaneDesc, Stats

### Community 109 - "Community 109"
Cohesion: 0.50
Nodes (4): release, if, needs, runs-on

## Knowledge Gaps
- **151 isolated node(s):** `Home`, `NewSite`, `Settings`, `Synchro`, `Grazing` (+146 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 618 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **88 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Enu` connect `Community 7` to `Community 0`, `Community 1`, `Community 2`, `Community 3`, `Community 4`, `Community 5`, `Community 9`, `Community 14`, `Community 19`, `Community 21`, `Community 22`, `Community 24`, `Community 29`, `Community 31`, `Community 32`, `Community 36`, `Community 39`, `Community 40`, `Community 55`, `Community 56`, `Community 60`, `Community 74`, `Community 78`, `Community 79`, `Community 82`, `Community 96`?**
  _High betweenness centrality (0.092) - this node is a cross-community bridge._
- **What connects `Home`, `NewSite`, `Settings` to the rest of the system?**
  _151 weakly-connected nodes found - possible missing edges._
- **Should `Community 0` be split into smaller, more focused modules?**
  _Cohesion score 0.07324244854317027 - nodes in this community are weakly interconnected._
- **Why does `V3` connect `Community 27` to `Community 0`, `Community 65`, `Community 66`, `Community 3`, `Community 7`, `Community 43`, `Community 78`, `Community 47`, `Community 17`, `Community 82`, `Community 21`, `Community 56`, `Community 57`?**
  _High betweenness centrality (0.060) - this node is a cross-community bridge._
- **Should `Community 1` be split into smaller, more focused modules?**
  _Cohesion score 0.055944055944055944 - nodes in this community are weakly interconnected._
- **Why does `LatLon` connect `Community 14` to `Community 0`, `Community 1`, `Community 7`, `Community 8`, `Community 9`, `Community 12`, `Community 15`, `Community 25`, `Community 29`, `Community 30`, `Community 34`, `Community 40`, `Community 44`, `Community 45`, `Community 55`, `Community 56`, `Community 60`, `Community 78`, `Community 79`, `Community 81`, `Community 86`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._
- **Should `Community 2` be split into smaller, more focused modules?**
  _Cohesion score 0.0656010656010656 - nodes in this community are weakly interconnected._
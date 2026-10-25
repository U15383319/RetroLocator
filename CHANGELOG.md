# Changelog

## [1.0.0]

### Added
- `/locate` falls back to modded structures when vanilla finds nothing
- Discovery of MapGenStructure-based structures, also after a restart (constructor tracking, chunk generator scan, remembered classes per dimension); the chunk generator is asked again with the structure's own name first
- Recording of template-based structures as they generate
- Recording of structures placed by IWorldGenerators, Forge terrain event listeners and mod WorldGenerator subclasses (coremod transformer), named after the innermost class that placed them
- Tab completion for modded structure ids, `*` wildcards, matching on any tail of the id's path
- `largeStructureBlocks`, `forcedGenerators` and `logCandidates` options
- `RetroLocaterAPI` for registering locators, structure sources and recording structures
- Recurrent Complex compat: locate its structures by name from its own generation record, decorations hidden by default
- Default `disabledGenerators`: Quark speleothems and Ice and Fire roost boulders; disabled generators also hide their existing records

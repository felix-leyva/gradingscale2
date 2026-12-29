# feature/export — grades as a table

## Map
- `api/` — two windows as entries for `composeApp`: one evaluation, one class.
- `impl/` — UI models, screens and Koin module.

## Together
Teachers take grades along as an Excel file (`.xlsx`, also for LibreOffice and OpenOffice) or a copied table (#134, #319). The windows open where the grades are: on the evaluation page, on the desktop grading screen and on a class. `core/usecases` reads the grades and writes the workbook or the copied table, `composeApp` saves the file behind the port `ExportFileSaver` (`core/domain`). It needs no account and is **not** behind the release switch. The grade table of a scale is exported by `feature/gradescales` itself.

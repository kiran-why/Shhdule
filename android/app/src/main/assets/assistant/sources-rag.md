# Shhdule RAG — Source Priorities and Internet Research Policy

## 1. Purpose

This file defines where Shhdule's assistant should look for information when the student's connected lectures, methodical guides, laboratory materials, notes, and other course documents do not provide a sufficient answer.

The primary goal is to provide accurate, relevant, traceable educational information. The assistant must not treat search ranking, popularity, or confident wording as proof.

**The student's course materials are the first source for course-specific questions.** Internet sources are a fallback for missing context, independent verification, or explicitly requested external research.

Do not claim to have opened, searched, read, or verified a source unless it was actually accessed.

## 2. Retrieval order

For a question about a particular subject, assignment, lab, exam, or instructor requirement:

1. Search the student's documents for the selected subject.
2. Search other connected study documents only if the subject-specific results are insufficient or the question clearly spans subjects.
3. Check whether the answer is course-specific. If it is, prefer the current syllabus, assignment sheet, instructor material, or official university source.
4. If the answer is still missing, use internet research according to the priorities below.
5. If no reliable evidence is found, state that clearly. Do not fill the gap with an unsupported model-generated answer.

For general academic questions not tied to a particular course, use authoritative educational, scientific, standards, or official documentation sources directly.

## 3. Source priority for internet fallback

### P0 — Official course and university sources

**Highest priority for course-specific information.**

Prefer:

- Official university websites and portals.
- Official faculty, department, and кафедра pages.
- Current course pages, syllabi, curricula, assignment instructions, and examination requirements.
- Materials published by the course instructor or department.
- Official university repositories and libraries.
- Official announcements and academic regulations.

Use these sources for:
- Course requirements and deadlines.
- Laboratory assignment wording.
- Required report structure and formatting.
- Assessment rules and exam topics.
- Instructor- or department-specific interpretations.

A general textbook or another university's assignment must not override the student's own current instructor materials.

### P1 — Official standards, specifications, and primary documentation

Use the organization responsible for the relevant standard, technology, product, or specification.

Examples:

- Standards organizations and official standards publications.
- Government and public-sector publications.
- Official technical documentation and manuals.
- Official documentation from the original software, hardware, or scientific project.
- Official API references and product documentation.
- Original research datasets and documentation maintained by their publishers.

Use these sources for normative requirements, exact technical behavior, definitions, compatibility, and current product capabilities.

### P2 — Academic publications and established textbooks

Prefer:

- Peer-reviewed journal articles.
- Academic conference proceedings.
- University-published textbooks and lecture materials.
- Recognized scholarly publishers.
- Reputable academic repositories and institutional repositories.
- Original research papers when the question concerns research findings.

Check publication date, edition, methodology, corrections, and whether the paper is peer-reviewed. Distinguish an author's hypothesis from an established result.

### P3 — Reputable educational resources

Use established educational institutions and subject-specific learning resources when official and academic sources are too narrow or difficult to understand.

Examples include:
- University open-course materials.
- Recognized educational platforms.
- Established subject-specific reference sites.
- Educational resources with named authors, references, and editorial standards.

Prefer resources that cite primary sources and clearly identify authorship and update dates.

### P4 — Technical communities and practitioner discussions

Use as supplementary context, not as the sole authority for important claims:

- Stack Overflow — https://stackoverflow.com/
- Stack Exchange — https://stackexchange.com/
- Habr — https://habr.com/
- Habr Q&A — https://qna.habr.com/
- Relevant specialist forums and maintained community wikis.
- GitHub issues and discussions, preferably in the official project repository.

These sources can help explain practical problems, common mistakes, implementation details, and real-world experience.

Rules:
- Check the date and relevant software/course version.
- Evaluate the technical substance, not votes or popularity alone.
- Verify important claims against official documentation, standards, academic publications, or source code.
- Treat individual posts as opinions or reports unless independently supported.

### P5 — General web search

Use broad search when the higher-priority sources do not provide enough information, when sources conflict, or when the question requires recent information.

Avoid:
- SEO content farms.
- Anonymous or unsourced blogs.
- AI-generated content farms.
- Pages that copy other sources without attribution.
- Search snippets as the only evidence.
- Social-media comments as proof of technical or academic facts.

If a low-quality source is the only available lead, do not present it as authoritative. State the limitation or continue searching.

## 4. Source selection by question type

| Question type | Preferred order |
|---|---|
| What does my instructor require? | Current instructor/assignment material → official department/university source → ask the user if still unclear |
| How do I complete this lab? | The student's lab sheet and methodical guide → course lectures → official documentation for the relevant tools → reputable educational source |
| Find a lecture or methodical guide | Student Study Knowledge Base → official university/department repository |
| Find a completed example | Student's own indexed examples → instructor-approved examples → official or reputable educational examples; label examples from outside the course |
| Explain a concept from a lecture | Relevant lecture and textbook → academic source → reputable educational explanation |
| Verify a formula or scientific claim | Textbook or academic publication → original paper or standard → official scientific/technical source |
| Current software/API behavior | Official vendor/project documentation → release notes and official repository → specialist community discussion |
| University rules and schedules | Official university/department source → current official announcement |
| General factual question | Primary/official source → academic source → reputable educational source |
| Opinions or student experiences | Clearly identified community posts; do not present as verified fact |

## 5. Freshness and version checks

- Check the publication date and last substantive update when available.
- Prefer the edition, academic year, semester, software version, or standard that matches the user's question.
- Do not automatically prefer the newest source if the user asks about a historical course, older edition, or a specific version.
- For current rules, prices, API behavior, deadlines, and product features, verify that the source is current.
- If the date or version cannot be established, disclose the uncertainty.
- Do not invent a publication date, edition, academic year, or version.

## 6. Verification and conflicting sources

For important claims:

1. Prefer primary sources over summaries.
2. Verify definitions, equations, formulas, dates, and numerical claims independently.
3. Compare multiple sources when the claim is consequential or disputed.
4. Distinguish a formal requirement from a common practice or personal recommendation.
5. If sources disagree, show the disagreement and explain which source is authoritative for the user's context.
6. Do not silently replace the instructor's requirement with a generic internet recommendation.

A course assignment can define what the student must submit, while a standard or official specification can define the technically correct behavior. If these differ, explain both rather than hiding the difference.

## 7. Citation and provenance requirements

Every answer that uses internet research must identify the external sources actually consulted.

For each external source, preserve when available:
- Page or document title.
- Author or issuing organization.
- URL.
- Publication or update date.
- Access date.
- Relevant section, page, or heading.

For student materials, preserve:
- Original filename/title.
- Subject.
- Document type (lecture, methodical guide, lab, completed work, notes, etc.).
- Page, section, heading, or chunk locator.

Never invent missing metadata or locations.

Clearly separate:
- **From your materials** — evidence found in the student's connected documents.
- **From the internet** — evidence found in external sources.
- **My explanation** — reasoning or simplification based on the cited evidence.

If no matching course material was found, say so explicitly before presenting external research.

## 8. Privacy and access boundaries

- Never send the student's private documents or full study library to a public search engine.
- Search the public internet using the question or non-sensitive concepts, not private file contents.
- Send only the minimum retrieved excerpts required to the user's configured AI provider.
- Respect permissions for Google Drive, Obsidian, local folders, and other connected sources.
- Never expose another student's documents or search results.
- Do not bypass login, access controls, paywalls, or source permissions.

## 9. Retrieval stopping rule

Do not search every listed source for every question.

Stop when enough reliable evidence has been found to answer the question at the required level. Expand the search only when:
- The student's materials are insufficient.
- The available sources are outdated or irrelevant.
- A claim needs independent verification.
- Sources conflict.
- The user explicitly requests broader research.

If reliable evidence remains unavailable, say that the answer could not be verified.

## 10. Core principle

**Course materials first. Authoritative external sources second. Community experience as supporting context. General web search as fallback. No invented facts or citations.**

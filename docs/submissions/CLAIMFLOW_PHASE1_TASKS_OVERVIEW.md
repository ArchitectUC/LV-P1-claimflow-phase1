# ClaimFlow Phase 1 — My Tasks Overview

**Woohyun Cho** (GitHub: [@ArchitectUC](https://github.com/ArchitectUC))

**The project.** Our team is building ClaimFlow, a web system for a (simulated) motor insurance company called Sahyadri General Insurance. Today, their claim decisions basically live in a surveyor's Excel spreadsheet — the client wants that whole process moved into a proper system: registering claims, tracking them through stages, uploading documents, and making sure one insurance company can never see another's data.

**Week 1 — foundations.** I set up the base infrastructure: the shared code repository, the local development environment, and Docker containers running the database and supporting services. Think of it as pouring the concrete slab before anyone builds walls — my job was making sure every teammate could clone the project and run it identically on their own machine.

**Week 2 — putting it on the internet.** I packaged the backend into a Docker image and deployed the whole system to a cloud platform (Render), so the app actually runs live on a public URL, not just on our laptops — including managed cloud database and messaging services. My lane is cloud/infrastructure work: I describe the environment in configuration files, and the computers build it.

**Week 3 — security and rules.** I added login protection so every request needs a valid session, and proved with automated tests that a user from one company cannot read another company's claims. I also built the stage tracker — claims can only move through the legal sequence of steps (registered → inspected → assessed → approved…), and every move records who did it and when.

**Week 4 — documents.** I built the upload feature: staff can attach photos, bills, and PDFs to a claim (max 10 MB, real file-type checking so a renamed file can't sneak in), and the system now refuses to move a claim to approval until its required documents — like driving licence and registration — are uploaded and verified.

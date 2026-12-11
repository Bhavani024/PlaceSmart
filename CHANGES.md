# What changed

## Roles
- ADMIN (application admin) - full control: add/verify/remove colleges, add/remove students, enable/disable users, manage all jobs.
- COLLEGE_ADMIN - exactly one per college (DB-unique). Manages roll numbers, students, recruiter verification and jobs.
- STUDENT - no open registration: sign-up needs college + roll number that the college admin added.
- RECRUITER - picks colleges at sign-up; each college admin verifies them.

## Flows
1. A college APPLIES at /register/college (name, address, city, contact person, email, phone). No password is chosen.
   The super admin accepts it (Admin > Colleges > "Accept & email login"): the single admin account is created with a
   generated temporary password which is emailed to the contact address. The admin should change it (Account menu).
   If SMTP is not configured (spring.mail.* in application.properties) the details are shown to the super admin on
   screen so they can be passed on. The super admin can also add a college directly, reject, suspend or remove one.
2. College admin adds roll numbers: upload a CSV / Excel file, add one roll number, or paste many (College > Roll numbers).
   College admin can view, enable/disable and DELETE students.
3. Student signs up at /register/student with name, roll no, email, password, college.
   The (college, roll no) pair must be on the list and unused -> one account per roll number.
4. Student uploads a resume on the profile page (PDF/DOCX/TXT); skills are extracted and merged into the skills list; jobs are ranked by match.
5. Recruiter signs up, college admin verifies -> recruiter can post jobs visible to that college's students.
   College admins can also post jobs themselves (visible only to their college).
6. Apply rules (enforced on the server, shown on the job page): CGPA >= job minimum, backlogs <= job maximum, branch allowed,
   and a placed student can apply only to jobs paying MORE than their current package.
   Marking an application SELECTED marks the student placed at that package (highest wins; un-selecting recomputes).

## Students can edit
email, phone, branch, CGPA, backlogs, graduation year, skills, summary, resume, password. NOT name / roll number / college.

## Upgrade note
The `colleges` table gained address/contact columns; an old `colleges` table with a NOT NULL `address` column caused "Field address doesn't have a default value".
The schema changed a lot (new tables, job.approved removed, job.recruiter_id -> posted_by_id).
Drop the old database once (`DROP DATABASE placesmart;`) and let Hibernate recreate it.
Default app admin is still admin@placesmart.com / admin123 (application.properties).
Resumes are saved in ./uploads/resumes (placesmart.resume.dir).

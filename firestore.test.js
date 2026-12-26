const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const STUDENT_OWNER = "student_owner";
const STUDENT_APPLICANT = "student_applicant";
const STUDENT_THIRD = "student_third";
const MENTOR_PENDING = "mentor_pending";
const MENTOR_APPROVED = "mentor_approved";

const pastTime = () => new Date(Date.now() - 5000);

function studentProfile(uid, name, overrides = {}) {
  const ts = pastTime();
  return {
    userId: uid,
    role: "student",
    fullName: name,
    college: "CSPIT, CHARUSAT",
    degree: "B.Tech CSE",
    batchYear: "2027",
    skills: ["Kotlin", "Compose"],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function mentorProfile(uid, name, overrides = {}) {
  const ts = pastTime();
  return {
    userId: uid,
    role: "mentor",
    fullName: name,
    mentorRoleTitle: "Staff Engineer",
    mentorOrganization: "Example Org",
    mentorTopics: ["Android"],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function projectDoc(ownerId, overrides = {}) {
  const ts = pastTime();
  return {
    ownerId,
    ownerName: "Owner Student",
    title: "Campus Queue",
    brief: "Lightweight real-time queue tracker for lab check-ins.",
    category: "Academic",
    openRoles: ["Android Dev", "UI/UX"],
    teamSize: 2,
    filledSeats: 1,
    beginnerFriendly: true,
    memberUids: [ownerId],
    status: "open",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function ownerMemberDoc(projectId, ownerId, name = "Owner Student") {
  return {
    projectId,
    projectOwnerId: ownerId,
    userId: ownerId,
    fullName: name,
    memberRole: "owner",
    assignedRole: "Owner",
    joinedAt: pastTime(),
  };
}

function joinRequestDoc(projectId, ownerId, applicantId, overrides = {}) {
  const ts = pastTime();
  return {
    projectId,
    projectTitle: "Campus Queue",
    ownerId,
    applicantId,
    applicantName: "Applicant Student",
    applicantDegree: "B.Tech IT",
    applicantSkills: ["Kotlin"],
    requestedRole: "Android Dev",
    pitchNote: "Happy to build the Compose UI.",
    status: "pending",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function taskDoc(projectId, creatorId, assigneeId, overrides = {}) {
  const ts = pastTime();
  return {
    projectId,
    title: "Build task list UI",
    description: "Create Compose cards for tasks.",
    assigneeId,
    assigneeName: "Applicant Student",
    status: "todo",
    evidenceLink: "",
    createdById: creatorId,
    createdByName: "Owner Student",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function messageDoc(projectId, senderId, senderName, senderRole = "student", text = "Hello team!") {
  return {
    projectId,
    senderId,
    senderName,
    senderRole,
    text,
    createdAt: pastTime(),
  };
}

function mentorRequestDoc(projectId, ownerId, mentorId, overrides = {}) {
  const ts = pastTime();
  return {
    projectId,
    projectTitle: "Campus Queue",
    projectCategory: "Academic",
    ownerId,
    ownerName: "Owner Student",
    mentorId,
    mentorName: "Approved Mentor",
    note: "Would love weekly architecture feedback.",
    status: "pending",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

async function seedProjectWithMembersAndMentor(projectId = "proj_ws", mentorUid = null) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const base = {
      ...projectDoc(STUDENT_OWNER, {
        teamSize: 3,
        filledSeats: 2,
        memberUids: [STUDENT_OWNER, STUDENT_APPLICANT],
        status: "open",
      }),
    };
    if (mentorUid) base.mentorUid = mentorUid;
    await db.collection("projects").doc(projectId).set(base);
    await db.collection("projects").doc(projectId).collection("members").doc(STUDENT_OWNER).set(
      ownerMemberDoc(projectId, STUDENT_OWNER)
    );
    await db.collection("projects").doc(projectId).collection("members").doc(STUDENT_APPLICANT).set({
      projectId,
      projectOwnerId: STUDENT_OWNER,
      userId: STUDENT_APPLICANT,
      fullName: "Applicant Student",
      memberRole: "member",
      assignedRole: "Android Dev",
      joinRequestId: `${projectId}_${STUDENT_APPLICANT}`,
      joinedAt: pastTime(),
    });
  });
}

async function seedUsers() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(STUDENT_OWNER).set(studentProfile(STUDENT_OWNER, "Owner Student"));
    await db.collection("users").doc(STUDENT_APPLICANT).set(studentProfile(STUDENT_APPLICANT, "Applicant Student"));
    await db.collection("users").doc(STUDENT_THIRD).set(studentProfile(STUDENT_THIRD, "Third Student"));
    await db.collection("users").doc(MENTOR_PENDING).set(mentorProfile(MENTOR_PENDING, "Pending Mentor"));
    await db.collection("users").doc(MENTOR_APPROVED).set({
      ...mentorProfile(MENTOR_APPROVED, "Approved Mentor"),
      approvalStatus: "approved",
    });
  });
}

function authedDb(uid, email = `${uid}@charusat.edu.in`, verified = true) {
  return testEnv.authenticatedContext(uid, { email, email_verified: verified }).firestore();
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

// ================= STEP 1 TESTS =================

test("Unauthenticated users cannot read or write /users or /projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(STUDENT_OWNER).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("projects").where("status", "in", ["open", "full"]).get());
  await assertFails(unauthDb.collection("users").doc(STUDENT_OWNER).set(studentProfile(STUDENT_OWNER, "A")));
});

test("Student creation enforces verified @charusat.edu.in and blocks approvalStatus/email", async () => {
  const okDb = authedDb(STUDENT_OWNER, "22CE001@CHARUSAT.EDU.IN", true);
  await assertSucceeds(okDb.collection("users").doc(STUDENT_OWNER).set(studentProfile(STUDENT_OWNER, "Owner")));

  const gmailDb = authedDb("bad_gmail", "user@gmail.com", true);
  await assertFails(gmailDb.collection("users").doc("bad_gmail").set(studentProfile("bad_gmail", "Bad")));

  const unverifiedDb = authedDb("bad_unverified", "22ce002@charusat.edu.in", false);
  await assertFails(unverifiedDb.collection("users").doc("bad_unverified").set(studentProfile("bad_unverified", "Bad")));

  const withEmailDb = authedDb("bad_email", "22ce003@charusat.edu.in", true);
  await assertFails(withEmailDb.collection("users").doc("bad_email").set(studentProfile("bad_email", "Bad", { email: "22ce003@charusat.edu.in" })));
  await assertFails(withEmailDb.collection("users").doc("bad_email").set(studentProfile("bad_email", "Bad", { approvalStatus: "approved" })));
});

test("Mentor creation forbids approvalStatus; role and approvalStatus are immutable and undeletable", async () => {
  const mentorDb = authedDb(MENTOR_PENDING, "mentor@gmail.com", true);
  await assertSucceeds(mentorDb.collection("users").doc(MENTOR_PENDING).set(mentorProfile(MENTOR_PENDING, "Mentor")));
  await assertFails(mentorDb.collection("users").doc("m_try").set(mentorProfile("m_try", "M", { approvalStatus: "approved" })));
  await assertFails(mentorDb.collection("users").doc(MENTOR_PENDING).update({ approvalStatus: "approved", updatedAt: pastTime() }));
  await assertFails(mentorDb.collection("users").doc(MENTOR_PENDING).update({ role: "student", updatedAt: pastTime() }));
  await assertFails(mentorDb.collection("users").doc(MENTOR_PENDING).delete());
});

// ================= STEP 2 TESTS =================

test("Student posts project atomically with owner member doc; standalone project write fails; mentors cannot post", async () => {
  await seedUsers();
  const ownerDb = authedDb(STUDENT_OWNER);
  const projRef = ownerDb.collection("projects").doc("proj_1");
  const ownerMemberRef = projRef.collection("members").doc(STUDENT_OWNER);

  // Fails without creating owner member doc in the same batch
  await assertFails(projRef.set(projectDoc(STUDENT_OWNER)));

  // Mentor cannot post a project
  const mentorDb = authedDb(MENTOR_APPROVED, "mentor@example.com", true);
  const mBatch = mentorDb.batch();
  mBatch.set(mentorDb.collection("projects").doc("proj_m"), projectDoc(MENTOR_APPROVED));
  mBatch.set(mentorDb.collection("projects").doc("proj_m").collection("members").doc(MENTOR_APPROVED), ownerMemberDoc("proj_m", MENTOR_APPROVED));
  await assertFails(mBatch.commit());

  // Succeeds atomically for student
  const batch = ownerDb.batch();
  batch.set(projRef, projectDoc(STUDENT_OWNER));
  batch.set(ownerMemberRef, ownerMemberDoc("proj_1", STUDENT_OWNER));
  await assertSucceeds(batch.commit());

  // Explore query works
  await assertSucceeds(ownerDb.collection("projects").where("status", "in", ["open", "full"]).get());
  // Unfiltered list fails
  await assertFails(ownerDb.collection("projects").get());
});

test("Students apply to open projects; no self-apply, duplicate-apply, full-project apply, or mentor apply", async () => {
  await seedUsers();
  const ownerDb = authedDb(STUDENT_OWNER);
  const applicantDb = authedDb(STUDENT_APPLICANT);
  const mentorDb = authedDb(MENTOR_APPROVED, "mentor@example.com", true);

  // Create open project (teamSize 2, filledSeats 1)
  const b1 = ownerDb.batch();
  b1.set(ownerDb.collection("projects").doc("proj_open"), projectDoc(STUDENT_OWNER));
  b1.set(ownerDb.collection("projects").doc("proj_open").collection("members").doc(STUDENT_OWNER), ownerMemberDoc("proj_open", STUDENT_OWNER));
  await assertSucceeds(b1.commit());

  // Self-apply rejected
  await assertFails(
    ownerDb.collection("joinRequests").doc(`proj_open_${STUDENT_OWNER}`).set(
      joinRequestDoc("proj_open", STUDENT_OWNER, STUDENT_OWNER)
    )
  );

  // Mentor apply rejected
  await assertFails(
    mentorDb.collection("joinRequests").doc(`proj_open_${MENTOR_APPROVED}`).set(
      joinRequestDoc("proj_open", STUDENT_OWNER, MENTOR_APPROVED)
    )
  );

  // Non-deterministic request ID rejected
  await assertFails(
    applicantDb.collection("joinRequests").doc("random_id").set(
      joinRequestDoc("proj_open", STUDENT_OWNER, STUDENT_APPLICANT)
    )
  );

  // Valid apply succeeds
  const reqId = `proj_open_${STUDENT_APPLICANT}`;
  await assertSucceeds(
    applicantDb.collection("joinRequests").doc(reqId).set(
      joinRequestDoc("proj_open", STUDENT_OWNER, STUDENT_APPLICANT)
    )
  );

  // Third student cannot read applicant's join request
  const thirdDb = authedDb(STUDENT_THIRD);
  await assertFails(thirdDb.collection("joinRequests").doc(reqId).get());

  // Applicant and owner can query their own join requests
  await assertSucceeds(applicantDb.collection("joinRequests").where("applicantId", "==", STUDENT_APPLICANT).get());
  await assertSucceeds(ownerDb.collection("joinRequests").where("ownerId", "==", STUDENT_OWNER).get());
});

test("Only owner can accept (atomically with member + seat increment) or decline; full projects reject more applicants", async () => {
  await seedUsers();
  const ownerDb = authedDb(STUDENT_OWNER);
  const applicantDb = authedDb(STUDENT_APPLICANT);
  const thirdDb = authedDb(STUDENT_THIRD);

  // Create teamSize 2 project + application
  const b1 = ownerDb.batch();
  b1.set(ownerDb.collection("projects").doc("proj_1"), projectDoc(STUDENT_OWNER, { teamSize: 2, filledSeats: 1 }));
  b1.set(ownerDb.collection("projects").doc("proj_1").collection("members").doc(STUDENT_OWNER), ownerMemberDoc("proj_1", STUDENT_OWNER));
  await assertSucceeds(b1.commit());

  const reqId = `proj_1_${STUDENT_APPLICANT}`;
  await assertSucceeds(
    applicantDb.collection("joinRequests").doc(reqId).set(
      joinRequestDoc("proj_1", STUDENT_OWNER, STUDENT_APPLICANT)
    )
  );

  // Applicant CANNOT self-accept
  await assertFails(
    applicantDb.collection("joinRequests").doc(reqId).update({ status: "accepted", updatedAt: pastTime() })
  );

  // Owner CANNOT accept only joinRequest without creating member & updating project
  await assertFails(
    ownerDb.collection("joinRequests").doc(reqId).update({ status: "accepted", updatedAt: pastTime() })
  );

  // Owner CANNOT bump seat count alone without creating member doc
  await assertFails(
    ownerDb.collection("projects").doc("proj_1").update({
      filledSeats: 2,
      memberUids: [STUDENT_OWNER, STUDENT_APPLICANT],
      status: "full",
      lastJoinedMemberId: STUDENT_APPLICANT,
      updatedAt: pastTime(),
    })
  );

  // Atomic accept transaction: updates project + creates member + updates joinRequest
  const acceptBatch = ownerDb.batch();
  acceptBatch.update(ownerDb.collection("projects").doc("proj_1"), {
    filledSeats: 2,
    memberUids: [STUDENT_OWNER, STUDENT_APPLICANT],
    status: "full",
    lastJoinedMemberId: STUDENT_APPLICANT,
    updatedAt: pastTime(),
  });
  acceptBatch.set(ownerDb.collection("projects").doc("proj_1").collection("members").doc(STUDENT_APPLICANT), {
    projectId: "proj_1",
    projectOwnerId: STUDENT_OWNER,
    userId: STUDENT_APPLICANT,
    fullName: "Applicant Student",
    memberRole: "member",
    assignedRole: "Android Dev",
    joinRequestId: reqId,
    joinedAt: pastTime(),
  });
  acceptBatch.update(ownerDb.collection("joinRequests").doc(reqId), {
    status: "accepted",
    updatedAt: pastTime(),
  });
  await assertSucceeds(acceptBatch.commit());

  // Now project is FULL — third student CANNOT apply
  await assertFails(
    thirdDb.collection("joinRequests").doc(`proj_1_${STUDENT_THIRD}`).set(
      joinRequestDoc("proj_1", STUDENT_OWNER, STUDENT_THIRD)
    )
  );
});

// ================= STEP 3 TESTS =================

test("Members subcollection is readable only by project members and accepted mentor", async () => {
  await seedUsers();
  await seedProjectWithMembersAndMentor("proj_ws", MENTOR_APPROVED);

  const ownerDb = authedDb(STUDENT_OWNER);
  const memberDb = authedDb(STUDENT_APPLICANT);
  const outsiderDb = authedDb(STUDENT_THIRD);
  const mentorDb = authedDb(MENTOR_APPROVED, "mentor@example.com", true);
  const pendingMentorDb = authedDb(MENTOR_PENDING, "pending@example.com", true);

  await assertSucceeds(ownerDb.collection("projects").doc("proj_ws").collection("members").get());
  await assertSucceeds(memberDb.collection("projects").doc("proj_ws").collection("members").get());
  await assertSucceeds(mentorDb.collection("projects").doc("proj_ws").collection("members").get());
  await assertFails(outsiderDb.collection("projects").doc("proj_ws").collection("members").get());
  await assertFails(pendingMentorDb.collection("projects").doc("proj_ws").collection("members").get());
  await assertSucceeds(memberDb.collection("projects").where("memberUids", "array-contains", STUDENT_APPLICANT).get());
});

test("Tasks are visible only to members and accepted mentor; only members write; evidenceLink validated", async () => {
  await seedUsers();
  await seedProjectWithMembersAndMentor("proj_ws", MENTOR_APPROVED);

  const ownerDb = authedDb(STUDENT_OWNER);
  const memberDb = authedDb(STUDENT_APPLICANT);
  const outsiderDb = authedDb(STUDENT_THIRD);
  const mentorDb = authedDb(MENTOR_APPROVED, "mentor@example.com", true);

  // Non-member and mentor cannot create tasks
  await assertFails(outsiderDb.collection("tasks").doc("t_out").set(taskDoc("proj_ws", STUDENT_THIRD, STUDENT_OWNER)));
  await assertFails(mentorDb.collection("tasks").doc("t_m").set(taskDoc("proj_ws", MENTOR_APPROVED, STUDENT_OWNER)));

  // Assignee must be a member of the project
  await assertFails(ownerDb.collection("tasks").doc("t_bad_assignee").set(taskDoc("proj_ws", STUDENT_OWNER, STUDENT_THIRD)));

  // Invalid evidenceLink scheme rejected
  await assertFails(
    ownerDb.collection("tasks").doc("t_bad_link").set(
      taskDoc("proj_ws", STUDENT_OWNER, STUDENT_APPLICANT, { evidenceLink: "javascript:alert(1)" })
    )
  );

  // Valid task creation by owner succeeds
  await assertSucceeds(
    ownerDb.collection("tasks").doc("t1").set(
      taskDoc("proj_ws", STUDENT_OWNER, STUDENT_APPLICANT)
    )
  );

  // Read / list checks (query constrained by projectId)
  await assertSucceeds(memberDb.collection("tasks").where("projectId", "==", "proj_ws").get());
  await assertSucceeds(mentorDb.collection("tasks").where("projectId", "==", "proj_ws").get());
  await assertFails(outsiderDb.collection("tasks").doc("t1").get());
  await assertFails(outsiderDb.collection("tasks").where("projectId", "==", "proj_ws").get());

  // Member updates status + valid https evidence link
  await assertSucceeds(
    memberDb.collection("tasks").doc("t1").update({
      status: "done",
      evidenceLink: "https://github.com/example/repo/pull/1",
      updatedAt: pastTime(),
    })
  );

  // Mentor cannot modify task status
  await assertFails(
    mentorDb.collection("tasks").doc("t1").update({
      status: "todo",
      updatedAt: pastTime(),
    })
  );

  // Non-creator non-owner member cannot delete task; owner can
  await assertFails(memberDb.collection("tasks").doc("t1").delete());
  await assertSucceeds(ownerDb.collection("tasks").doc("t1").delete());
});

test("Team chat messages are visible and writable only by members and accepted mentor; immutable", async () => {
  await seedUsers();
  await seedProjectWithMembersAndMentor("proj_ws", MENTOR_APPROVED);

  const ownerDb = authedDb(STUDENT_OWNER);
  const memberDb = authedDb(STUDENT_APPLICANT);
  const outsiderDb = authedDb(STUDENT_THIRD);
  const mentorDb = authedDb(MENTOR_APPROVED, "mentor@example.com", true);
  const pendingMentorDb = authedDb(MENTOR_PENDING, "pending@example.com", true);

  // Outsider & unaccepted mentor denied
  await assertFails(outsiderDb.collection("messages").doc("m_out").set(messageDoc("proj_ws", STUDENT_THIRD, "Third")));
  await assertFails(pendingMentorDb.collection("messages").doc("m_pm").set(messageDoc("proj_ws", MENTOR_PENDING, "PM", "mentor")));

  // Role spoofing denied
  await assertFails(ownerDb.collection("messages").doc("m_spoof").set(messageDoc("proj_ws", STUDENT_OWNER, "Owner", "mentor")));

  // Member and accepted mentor can send messages
  await assertSucceeds(ownerDb.collection("messages").doc("m1").set(messageDoc("proj_ws", STUDENT_OWNER, "Owner Student", "student", "Welcome!")));
  await assertSucceeds(mentorDb.collection("messages").doc("m2").set(messageDoc("proj_ws", MENTOR_APPROVED, "Approved Mentor", "mentor", "Happy to guide.")));

  // Read / list checks
  await assertSucceeds(memberDb.collection("messages").where("projectId", "==", "proj_ws").get());
  await assertSucceeds(mentorDb.collection("messages").where("projectId", "==", "proj_ws").get());
  await assertFails(outsiderDb.collection("messages").doc("m1").get());
  await assertFails(outsiderDb.collection("messages").where("projectId", "==", "proj_ws").get());
  await assertFails(pendingMentorDb.collection("messages").where("projectId", "==", "proj_ws").get());

  // Messages are immutable
  await assertFails(ownerDb.collection("messages").doc("m1").update({ text: "Edited" }));
  await assertFails(ownerDb.collection("messages").doc("m1").delete());
});

// ================= STEP 4 TESTS =================

test("Approved mentor directory lists only approved mentors", async () => {
  await seedUsers();
  const studentDb = authedDb(STUDENT_OWNER);
  const snap = await assertSucceeds(
    studentDb.collection("users").where("role", "==", "mentor").where("approvalStatus", "==", "approved").get()
  );
  if (snap.docs.length !== 1 || snap.docs[0].id !== MENTOR_APPROVED) {
    throw new Error(`Expected only approved mentor, got ${snap.docs.map((d) => d.id)}`);
  }
  await assertFails(studentDb.collection("users").where("role", "==", "mentor").get());
});

test("Only project owner can request an approved mentor; mentors cannot self-attach without acceptance", async () => {
  await seedUsers();
  await seedProjectWithMembersAndMentor("proj_m", null);

  const ownerDb = authedDb(STUDENT_OWNER);
  const memberDb = authedDb(STUDENT_APPLICANT);
  const approvedMentorDb = authedDb(MENTOR_APPROVED, "mentor@example.com", true);
  const pendingMentorDb = authedDb(MENTOR_PENDING, "pending@example.com", true);

  // Non-owner member cannot request a mentor
  await assertFails(
    memberDb.collection("mentorRequests").doc(`proj_m_${MENTOR_APPROVED}`).set(
      mentorRequestDoc("proj_m", STUDENT_APPLICANT, MENTOR_APPROVED)
    )
  );

  // Owner cannot request a pending (unapproved) mentor
  await assertFails(
    ownerDb.collection("mentorRequests").doc(`proj_m_${MENTOR_PENDING}`).set(
      mentorRequestDoc("proj_m", STUDENT_OWNER, MENTOR_PENDING, { mentorName: "Pending Mentor" })
    )
  );

  // Mentor cannot unilaterally set mentorUid on project
  await assertFails(
    approvedMentorDb.collection("projects").doc("proj_m").update({
      mentorUid: MENTOR_APPROVED,
      mentorName: "Approved Mentor",
      updatedAt: pastTime(),
    })
  );

  // Mentor cannot create a mentorRequest
  await assertFails(
    approvedMentorDb.collection("mentorRequests").doc(`proj_m_${MENTOR_APPROVED}`).set(
      mentorRequestDoc("proj_m", STUDENT_OWNER, MENTOR_APPROVED)
    )
  );

  // Valid owner request succeeds
  const reqId = `proj_m_${MENTOR_APPROVED}`;
  await assertSucceeds(
    ownerDb.collection("mentorRequests").doc(reqId).set(
      mentorRequestDoc("proj_m", STUDENT_OWNER, MENTOR_APPROVED)
    )
  );

  // Before acceptance, mentor CANNOT read tasks, members, or messages
  await assertFails(approvedMentorDb.collection("projects").doc("proj_m").collection("members").get());
  await assertFails(approvedMentorDb.collection("tasks").where("projectId", "==", "proj_m").get());
  await assertFails(approvedMentorDb.collection("messages").where("projectId", "==", "proj_m").get());

  // Owner CANNOT self-accept the mentor request
  await assertFails(
    ownerDb.collection("mentorRequests").doc(reqId).update({ status: "accepted", updatedAt: pastTime() })
  );

  // Pending mentor cannot accept even if somehow targeted
  await assertFails(
    pendingMentorDb.collection("mentorRequests").doc(reqId).update({ status: "accepted", updatedAt: pastTime() })
  );

  // Approved mentor CANNOT mark request accepted without atomically updating project.mentorUid
  await assertFails(
    approvedMentorDb.collection("mentorRequests").doc(reqId).update({ status: "accepted", updatedAt: pastTime() })
  );

  // Atomic mentor acceptance transaction succeeds
  const acceptBatch = approvedMentorDb.batch();
  acceptBatch.update(approvedMentorDb.collection("projects").doc("proj_m"), {
    mentorUid: MENTOR_APPROVED,
    mentorName: "Approved Mentor",
    updatedAt: pastTime(),
  });
  acceptBatch.update(approvedMentorDb.collection("mentorRequests").doc(reqId), {
    status: "accepted",
    updatedAt: pastTime(),
  });
  await assertSucceeds(acceptBatch.commit());

  // After acceptance, mentor can query mentored teams, read workspace, and post written feedback
  await assertSucceeds(approvedMentorDb.collection("projects").where("mentorUid", "==", MENTOR_APPROVED).get());
  await assertSucceeds(approvedMentorDb.collection("projects").doc("proj_m").collection("members").get());
  await assertSucceeds(approvedMentorDb.collection("tasks").where("projectId", "==", "proj_m").get());
  await assertSucceeds(
    approvedMentorDb.collection("messages").doc("fb_1").set({
      ...messageDoc("proj_m", MENTOR_APPROVED, "Approved Mentor", "mentor", "Great milestone plan!"),
      messageType: "feedback",
    })
  );

  // Students CANNOT post mentor feedback messages
  await assertFails(
    ownerDb.collection("messages").doc("fb_fake").set({
      ...messageDoc("proj_m", STUDENT_OWNER, "Owner Student", "student", "Fake feedback"),
      messageType: "feedback",
    })
  );
});

test("Mentor can decline a pending request; owner can withdraw a pending request", async () => {
  await seedUsers();
  await seedProjectWithMembersAndMentor("proj_d", null);

  const ownerDb = authedDb(STUDENT_OWNER);
  const mentorDb = authedDb(MENTOR_APPROVED, "mentor@example.com", true);
  const reqId = `proj_d_${MENTOR_APPROVED}`;

  await assertSucceeds(
    ownerDb.collection("mentorRequests").doc(reqId).set(
      mentorRequestDoc("proj_d", STUDENT_OWNER, MENTOR_APPROVED)
    )
  );
  await assertSucceeds(
    mentorDb.collection("mentorRequests").doc(reqId).update({
      status: "declined",
      updatedAt: pastTime(),
    })
  );
  // After decline, mentor still cannot access workspace
  await assertFails(mentorDb.collection("projects").doc("proj_d").collection("members").get());
  await assertFails(mentorDb.collection("tasks").where("projectId", "==", "proj_d").get());
});

// ================= FIX 1–4 TESTS =================

test("Fix 1: Only students with a profile and approved mentors can list projects or approved mentors", async () => {
  await seedUsers();
  await seedProjectWithMembersAndMentor("proj_list", null);

  const studentDb = authedDb(STUDENT_OWNER);
  const approvedMentorDb = authedDb(MENTOR_APPROVED, "mentor@example.com", true);
  const pendingMentorDb = authedDb(MENTOR_PENDING, "pending@example.com", true);
  const noProfileDb = authedDb("no_profile_user", "new@charusat.edu.in", true);

  // Student with profile CAN list projects & approved mentors
  await assertSucceeds(studentDb.collection("projects").where("status", "in", ["open", "full"]).get());
  await assertSucceeds(
    studentDb.collection("users").where("role", "==", "mentor").where("approvalStatus", "==", "approved").get()
  );

  // Approved mentor CAN list projects & approved mentors
  await assertSucceeds(approvedMentorDb.collection("projects").where("status", "in", ["open", "full"]).get());
  await assertSucceeds(
    approvedMentorDb.collection("users").where("role", "==", "mentor").where("approvalStatus", "==", "approved").get()
  );

  // Pending mentor CANNOT list projects or approved mentors
  await assertFails(pendingMentorDb.collection("projects").where("status", "in", ["open", "full"]).get());
  await assertFails(
    pendingMentorDb.collection("users").where("role", "==", "mentor").where("approvalStatus", "==", "approved").get()
  );

  // Signed-in user without a profile CANNOT list projects or approved mentors
  await assertFails(noProfileDb.collection("projects").where("status", "in", ["open", "full"]).get());
  await assertFails(
    noProfileDb.collection("users").where("role", "==", "mentor").where("approvalStatus", "==", "approved").get()
  );
});

test("Fix 2: Every stored name must match that user's profile fullName", async () => {
  await seedUsers();
  const ownerDb = authedDb(STUDENT_OWNER);
  const applicantDb = authedDb(STUDENT_APPLICANT);
  const thirdDb = authedDb(STUDENT_THIRD);
  const mentorDb = authedDb(MENTOR_APPROVED, "mentor@example.com", true);

  // 1) Spoofed ownerName on project create fails; matching succeeds
  const badOwnerProj = ownerDb.batch();
  badOwnerProj.set(ownerDb.collection("projects").doc("proj_bad"), projectDoc(STUDENT_OWNER, { ownerName: "Fake Owner" }));
  badOwnerProj.set(ownerDb.collection("projects").doc("proj_bad").collection("members").doc(STUDENT_OWNER), ownerMemberDoc("proj_bad", STUDENT_OWNER));
  await assertFails(badOwnerProj.commit());

  // 2) Spoofed owner member fullName on project create fails
  const badOwnerMem = ownerDb.batch();
  badOwnerMem.set(ownerDb.collection("projects").doc("proj_bad2"), projectDoc(STUDENT_OWNER));
  badOwnerMem.set(ownerDb.collection("projects").doc("proj_bad2").collection("members").doc(STUDENT_OWNER), ownerMemberDoc("proj_bad2", STUDENT_OWNER, "Fake Member"));
  await assertFails(badOwnerMem.commit());

  // Seed a clean open project with STUDENT_OWNER and STUDENT_APPLICANT
  await seedProjectWithMembersAndMentor("proj_names", null);

  // 3) Spoofed applicantName on joinRequest create fails
  await assertFails(
    thirdDb.collection("joinRequests").doc(`proj_names_${STUDENT_THIRD}`).set(
      joinRequestDoc("proj_names", STUDENT_OWNER, STUDENT_THIRD, { applicantName: "Spoofed Name" })
    )
  );
  // Matching applicantName succeeds
  await assertSucceeds(
    thirdDb.collection("joinRequests").doc(`proj_names_${STUDENT_THIRD}`).set(
      joinRequestDoc("proj_names", STUDENT_OWNER, STUDENT_THIRD, { applicantName: "Third Student" })
    )
  );

  // 4) Spoofed member fullName on accept joinRequest fails
  const badAccept = ownerDb.batch();
  badAccept.update(ownerDb.collection("projects").doc("proj_names"), {
    filledSeats: 3,
    memberUids: [STUDENT_OWNER, STUDENT_APPLICANT, STUDENT_THIRD],
    status: "full",
    lastJoinedMemberId: STUDENT_THIRD,
    updatedAt: pastTime(),
  });
  badAccept.set(ownerDb.collection("projects").doc("proj_names").collection("members").doc(STUDENT_THIRD), {
    projectId: "proj_names",
    projectOwnerId: STUDENT_OWNER,
    userId: STUDENT_THIRD,
    fullName: "Wrong Name",
    memberRole: "member",
    assignedRole: "Android Dev",
    joinRequestId: `proj_names_${STUDENT_THIRD}`,
    joinedAt: pastTime(),
  });
  badAccept.update(ownerDb.collection("joinRequests").doc(`proj_names_${STUDENT_THIRD}`), {
    status: "accepted",
    updatedAt: pastTime(),
  });
  await assertFails(badAccept.commit());

  // 5) Spoofed creatorName / assigneeName on task create fails; matching succeeds
  await assertFails(
    ownerDb.collection("tasks").doc("t_bad_creator").set(
      taskDoc("proj_names", STUDENT_OWNER, STUDENT_APPLICANT, { createdByName: "Wrong Creator" })
    )
  );
  await assertFails(
    ownerDb.collection("tasks").doc("t_bad_assignee").set(
      taskDoc("proj_names", STUDENT_OWNER, STUDENT_APPLICANT, { assigneeName: "Wrong Assignee" })
    )
  );
  await assertSucceeds(
    ownerDb.collection("tasks").doc("t_ok").set(taskDoc("proj_names", STUDENT_OWNER, STUDENT_APPLICANT))
  );
  // Spoofed assigneeName on task update fails
  await assertFails(
    applicantDb.collection("tasks").doc("t_ok").update({
      assigneeId: STUDENT_OWNER,
      assigneeName: "Spoofed Owner",
      updatedAt: pastTime(),
    })
  );

  // 6) Spoofed senderName on message create fails
  await assertFails(
    ownerDb.collection("messages").doc("m_bad").set(
      messageDoc("proj_names", STUDENT_OWNER, "Imposter", "student", "Hi")
    )
  );

  // 7) Spoofed ownerName or mentorName on mentorRequest create fails
  await assertFails(
    ownerDb.collection("mentorRequests").doc(`proj_names_${MENTOR_APPROVED}`).set(
      mentorRequestDoc("proj_names", STUDENT_OWNER, MENTOR_APPROVED, { ownerName: "Fake Owner" })
    )
  );
  await assertFails(
    ownerDb.collection("mentorRequests").doc(`proj_names_${MENTOR_APPROVED}`).set(
      mentorRequestDoc("proj_names", STUDENT_OWNER, MENTOR_APPROVED, { mentorName: "Fake Mentor" })
    )
  );
  await assertSucceeds(
    ownerDb.collection("mentorRequests").doc(`proj_names_${MENTOR_APPROVED}`).set(
      mentorRequestDoc("proj_names", STUDENT_OWNER, MENTOR_APPROVED)
    )
  );

  // 8) Spoofed mentorName on atomic mentor accept fails; matching succeeds
  const badMentorAccept = mentorDb.batch();
  badMentorAccept.update(mentorDb.collection("projects").doc("proj_names"), {
    mentorUid: MENTOR_APPROVED,
    mentorName: "Not Real Name",
    updatedAt: pastTime(),
  });
  badMentorAccept.update(mentorDb.collection("mentorRequests").doc(`proj_names_${MENTOR_APPROVED}`), {
    status: "accepted",
    updatedAt: pastTime(),
  });
  await assertFails(badMentorAccept.commit());

  const okMentorAccept = mentorDb.batch();
  okMentorAccept.update(mentorDb.collection("projects").doc("proj_names"), {
    mentorUid: MENTOR_APPROVED,
    mentorName: "Approved Mentor",
    updatedAt: pastTime(),
  });
  okMentorAccept.update(mentorDb.collection("mentorRequests").doc(`proj_names_${MENTOR_APPROVED}`), {
    status: "accepted",
    updatedAt: pastTime(),
  });
  await assertSucceeds(okMentorAccept.commit());
});

test("Fix 3: Declined join and mentor requests can be resubmitted (declined -> pending) with same checks", async () => {
  await seedUsers();
  await seedProjectWithMembersAndMentor("proj_resub", null);

  const ownerDb = authedDb(STUDENT_OWNER);
  const thirdDb = authedDb(STUDENT_THIRD);
  const applicantDb = authedDb(STUDENT_APPLICANT);
  const mentorDb = authedDb(MENTOR_APPROVED, "mentor@example.com", true);

  // Join request: create -> decline -> resubmit
  const jReqId = `proj_resub_${STUDENT_THIRD}`;
  await assertSucceeds(
    thirdDb.collection("joinRequests").doc(jReqId).set(
      joinRequestDoc("proj_resub", STUDENT_OWNER, STUDENT_THIRD, { applicantName: "Third Student" })
    )
  );
  await assertSucceeds(
    ownerDb.collection("joinRequests").doc(jReqId).update({ status: "declined", updatedAt: pastTime() })
  );
  // Wrong user cannot resubmit
  await assertFails(
    applicantDb.collection("joinRequests").doc(jReqId).update({
      status: "pending",
      pitchNote: "Hijack",
      updatedAt: pastTime(),
    })
  );
  // Spoofed name on resubmit fails
  await assertFails(
    thirdDb.collection("joinRequests").doc(jReqId).update({
      status: "pending",
      applicantName: "Fake Third",
      updatedAt: pastTime(),
    })
  );
  // Valid resubmit succeeds
  await assertSucceeds(
    thirdDb.collection("joinRequests").doc(jReqId).update({
      status: "pending",
      applicantName: "Third Student",
      requestedRole: "UI/UX",
      pitchNote: "Updated portfolio and role.",
      updatedAt: pastTime(),
    })
  );

  // Mentor request: create -> decline -> resubmit
  const mReqId = `proj_resub_${MENTOR_APPROVED}`;
  await assertSucceeds(
    ownerDb.collection("mentorRequests").doc(mReqId).set(
      mentorRequestDoc("proj_resub", STUDENT_OWNER, MENTOR_APPROVED)
    )
  );
  await assertSucceeds(
    mentorDb.collection("mentorRequests").doc(mReqId).update({ status: "declined", updatedAt: pastTime() })
  );
  // Spoofed mentorName on resubmit fails
  await assertFails(
    ownerDb.collection("mentorRequests").doc(mReqId).update({
      status: "pending",
      mentorName: "Wrong Mentor",
      updatedAt: pastTime(),
    })
  );
  // Valid owner resubmit succeeds
  await assertSucceeds(
    ownerDb.collection("mentorRequests").doc(mReqId).update({
      status: "pending",
      ownerName: "Owner Student",
      mentorName: "Approved Mentor",
      note: "Updated scope and timeline.",
      updatedAt: pastTime(),
    })
  );
});

test("Fix 4: Member leave and owner remove update seats, reassign tasks, and revoke access atomically", async () => {
  await seedUsers();
  // Seed a FULL 2/2 project with a task assigned to STUDENT_APPLICANT and a chat message
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("projects").doc("proj_leave").set(
      projectDoc(STUDENT_OWNER, {
        teamSize: 2,
        filledSeats: 2,
        memberUids: [STUDENT_OWNER, STUDENT_APPLICANT],
        status: "full",
      })
    );
    await db.collection("projects").doc("proj_leave").collection("members").doc(STUDENT_OWNER).set(
      ownerMemberDoc("proj_leave", STUDENT_OWNER)
    );
    await db.collection("projects").doc("proj_leave").collection("members").doc(STUDENT_APPLICANT).set({
      projectId: "proj_leave",
      projectOwnerId: STUDENT_OWNER,
      userId: STUDENT_APPLICANT,
      fullName: "Applicant Student",
      memberRole: "member",
      assignedRole: "Android Dev",
      joinRequestId: `proj_leave_${STUDENT_APPLICANT}`,
      joinedAt: pastTime(),
    });
    await db.collection("tasks").doc("t_leave").set(
      taskDoc("proj_leave", STUDENT_OWNER, STUDENT_APPLICANT)
    );
    await db.collection("messages").doc("m_leave").set(
      messageDoc("proj_leave", STUDENT_OWNER, "Owner Student", "student", "Secret chat")
    );
  });

  const ownerDb = authedDb(STUDENT_OWNER);
  const memberDb = authedDb(STUDENT_APPLICANT);
  const outsiderDb = authedDb(STUDENT_THIRD);

  // Outsider cannot remove member
  const outRemove = outsiderDb.batch();
  outRemove.update(outsiderDb.collection("projects").doc("proj_leave"), {
    filledSeats: 1,
    memberUids: [STUDENT_OWNER],
    status: "open",
    lastRemovedMemberId: STUDENT_APPLICANT,
    updatedAt: pastTime(),
  });
  outRemove.delete(outsiderDb.collection("projects").doc("proj_leave").collection("members").doc(STUDENT_APPLICANT));
  await assertFails(outRemove.commit());

  // Cannot delete member doc alone without updating project
  await assertFails(
    memberDb.collection("projects").doc("proj_leave").collection("members").doc(STUDENT_APPLICANT).delete()
  );

  // Owner cannot leave or remove self
  const selfRemove = ownerDb.batch();
  selfRemove.update(ownerDb.collection("projects").doc("proj_leave"), {
    filledSeats: 1,
    memberUids: [STUDENT_APPLICANT],
    status: "open",
    lastRemovedMemberId: STUDENT_OWNER,
    updatedAt: pastTime(),
  });
  selfRemove.delete(ownerDb.collection("projects").doc("proj_leave").collection("members").doc(STUDENT_OWNER));
  await assertFails(selfRemove.commit());

  // Member leaves atomically (reopens project, deletes member doc, reassigns task to owner)
  const leaveBatch = memberDb.batch();
  leaveBatch.update(memberDb.collection("projects").doc("proj_leave"), {
    filledSeats: 1,
    memberUids: [STUDENT_OWNER],
    status: "open",
    lastRemovedMemberId: STUDENT_APPLICANT,
    updatedAt: pastTime(),
  });
  leaveBatch.delete(memberDb.collection("projects").doc("proj_leave").collection("members").doc(STUDENT_APPLICANT));
  leaveBatch.update(memberDb.collection("tasks").doc("t_leave"), {
    assigneeId: STUDENT_OWNER,
    assigneeName: "Owner Student",
    updatedAt: pastTime(),
  });
  await assertSucceeds(leaveBatch.commit());

  // Former member immediately loses access to tasks, members, and messages
  await assertFails(memberDb.collection("tasks").where("projectId", "==", "proj_leave").get());
  await assertFails(memberDb.collection("projects").doc("proj_leave").collection("members").get());
  await assertFails(memberDb.collection("messages").where("projectId", "==", "proj_leave").get());

  // Owner re-adds STUDENT_THIRD, then removes them atomically
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("projects").doc("proj_leave").update({
      filledSeats: 2,
      memberUids: [STUDENT_OWNER, STUDENT_THIRD],
      status: "full",
    });
    await db.collection("projects").doc("proj_leave").collection("members").doc(STUDENT_THIRD).set({
      projectId: "proj_leave",
      projectOwnerId: STUDENT_OWNER,
      userId: STUDENT_THIRD,
      fullName: "Third Student",
      memberRole: "member",
      assignedRole: "UI/UX",
      joinRequestId: `proj_leave_${STUDENT_THIRD}`,
      joinedAt: pastTime(),
    });
    await db.collection("tasks").doc("t_leave").update({
      assigneeId: STUDENT_THIRD,
      assigneeName: "Third Student",
    });
  });

  const ownerRemove = ownerDb.batch();
  ownerRemove.update(ownerDb.collection("projects").doc("proj_leave"), {
    filledSeats: 1,
    memberUids: [STUDENT_OWNER],
    status: "open",
    lastRemovedMemberId: STUDENT_THIRD,
    updatedAt: pastTime(),
  });
  ownerRemove.delete(ownerDb.collection("projects").doc("proj_leave").collection("members").doc(STUDENT_THIRD));
  ownerRemove.update(ownerDb.collection("tasks").doc("t_leave"), {
    assigneeId: STUDENT_OWNER,
    assigneeName: "Owner Student",
    updatedAt: pastTime(),
  });
  await assertSucceeds(ownerRemove.commit());
  await assertFails(outsiderDb.collection("tasks").where("projectId", "==", "proj_leave").get());
  await assertFails(outsiderDb.collection("messages").where("projectId", "==", "proj_leave").get());
});

test("Fix 4: Owner can close a project; closed projects block applications, resubmits, and mentor requests", async () => {
  await seedUsers();
  await seedProjectWithMembersAndMentor("proj_close", null);

  const ownerDb = authedDb(STUDENT_OWNER);
  const memberDb = authedDb(STUDENT_APPLICANT);
  const thirdDb = authedDb(STUDENT_THIRD);

  // Third student gets declined before project is closed
  const jReqId = `proj_close_${STUDENT_THIRD}`;
  await assertSucceeds(
    thirdDb.collection("joinRequests").doc(jReqId).set(
      joinRequestDoc("proj_close", STUDENT_OWNER, STUDENT_THIRD, { applicantName: "Third Student" })
    )
  );
  await assertSucceeds(
    ownerDb.collection("joinRequests").doc(jReqId).update({ status: "declined", updatedAt: pastTime() })
  );

  // Non-owner member cannot close the project
  await assertFails(
    memberDb.collection("projects").doc("proj_close").update({ status: "closed", updatedAt: pastTime() })
  );

  // Owner closes the project
  await assertSucceeds(
    ownerDb.collection("projects").doc("proj_close").update({ status: "closed", updatedAt: pastTime() })
  );

  // Closed project rejects resubmitting a declined join request
  await assertFails(
    thirdDb.collection("joinRequests").doc(jReqId).update({
      status: "pending",
      applicantName: "Third Student",
      updatedAt: pastTime(),
    })
  );

  // Closed project rejects new join requests
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc("student_fourth").set(studentProfile("student_fourth", "Fourth Student"));
  });
  const fourthDb = authedDb("student_fourth");
  await assertFails(
    fourthDb.collection("joinRequests").doc("proj_close_student_fourth").set(
      joinRequestDoc("proj_close", STUDENT_OWNER, "student_fourth", { applicantName: "Fourth Student" })
    )
  );

  // Closed project rejects mentor requests
  await assertFails(
    ownerDb.collection("mentorRequests").doc(`proj_close_${MENTOR_APPROVED}`).set(
      mentorRequestDoc("proj_close", STUDENT_OWNER, MENTOR_APPROVED)
    )
  );
});

// ================= REJOIN & RENAME BUG FIX TESTS =================

test("Bug 1: Leave then rejoin an open project (reusing accepted joinRequest with seat and permission checks)", async () => {
  await seedUsers();
  const ownerDb = authedDb(STUDENT_OWNER);
  const applicantDb = authedDb(STUDENT_APPLICANT);

  // Create open 2-seat project
  const createBatch = ownerDb.batch();
  createBatch.set(ownerDb.collection("projects").doc("proj_rejoin_leave"), projectDoc(STUDENT_OWNER, { teamSize: 2, filledSeats: 1 }));
  createBatch.set(ownerDb.collection("projects").doc("proj_rejoin_leave").collection("members").doc(STUDENT_OWNER), ownerMemberDoc("proj_rejoin_leave", STUDENT_OWNER));
  await assertSucceeds(createBatch.commit());

  // Apply and accept
  const reqId = `proj_rejoin_leave_${STUDENT_APPLICANT}`;
  await assertSucceeds(
    applicantDb.collection("joinRequests").doc(reqId).set(
      joinRequestDoc("proj_rejoin_leave", STUDENT_OWNER, STUDENT_APPLICANT)
    )
  );
  const accept1 = ownerDb.batch();
  accept1.update(ownerDb.collection("projects").doc("proj_rejoin_leave"), {
    filledSeats: 2,
    memberUids: [STUDENT_OWNER, STUDENT_APPLICANT],
    status: "full",
    lastJoinedMemberId: STUDENT_APPLICANT,
    updatedAt: pastTime(),
  });
  accept1.set(ownerDb.collection("projects").doc("proj_rejoin_leave").collection("members").doc(STUDENT_APPLICANT), {
    projectId: "proj_rejoin_leave",
    projectOwnerId: STUDENT_OWNER,
    userId: STUDENT_APPLICANT,
    fullName: "Applicant Student",
    memberRole: "member",
    assignedRole: "Android Dev",
    joinRequestId: reqId,
    joinedAt: pastTime(),
  });
  accept1.update(ownerDb.collection("joinRequests").doc(reqId), {
    status: "accepted",
    updatedAt: pastTime(),
  });
  await assertSucceeds(accept1.commit());

  // While still a member, CANNOT resubmit accepted request
  await assertFails(
    applicantDb.collection("joinRequests").doc(reqId).update({
      status: "pending",
      requestedRole: "UI/UX",
      pitchNote: "Should fail while still on team",
      updatedAt: pastTime(),
    })
  );

  // Member leaves atomically (project reopens 1/2)
  const leaveBatch = applicantDb.batch();
  leaveBatch.update(applicantDb.collection("projects").doc("proj_rejoin_leave"), {
    filledSeats: 1,
    memberUids: [STUDENT_OWNER],
    status: "open",
    lastRemovedMemberId: STUDENT_APPLICANT,
    updatedAt: pastTime(),
  });
  leaveBatch.delete(applicantDb.collection("projects").doc("proj_rejoin_leave").collection("members").doc(STUDENT_APPLICANT));
  await assertSucceeds(leaveBatch.commit());

  // After leaving, former member CAN reapply (accepted -> pending) with seat/role/permission checks
  await assertSucceeds(
    applicantDb.collection("joinRequests").doc(reqId).update({
      status: "pending",
      applicantName: "Applicant Student",
      requestedRole: "UI/UX",
      pitchNote: "Ready to rejoin for UI polish.",
      updatedAt: pastTime(),
    })
  );

  // Owner accepts again atomically
  const accept2 = ownerDb.batch();
  accept2.update(ownerDb.collection("projects").doc("proj_rejoin_leave"), {
    filledSeats: 2,
    memberUids: [STUDENT_OWNER, STUDENT_APPLICANT],
    status: "full",
    lastJoinedMemberId: STUDENT_APPLICANT,
    updatedAt: pastTime(),
  });
  accept2.set(ownerDb.collection("projects").doc("proj_rejoin_leave").collection("members").doc(STUDENT_APPLICANT), {
    projectId: "proj_rejoin_leave",
    projectOwnerId: STUDENT_OWNER,
    userId: STUDENT_APPLICANT,
    fullName: "Applicant Student",
    memberRole: "member",
    assignedRole: "UI/UX",
    joinRequestId: reqId,
    joinedAt: pastTime(),
  });
  accept2.update(ownerDb.collection("joinRequests").doc(reqId), {
    status: "accepted",
    updatedAt: pastTime(),
  });
  await assertSucceeds(accept2.commit());
});

test("Bug 1: Remove then rejoin an open project (blocked if full or closed)", async () => {
  await seedUsers();
  const ownerDb = authedDb(STUDENT_OWNER);
  const applicantDb = authedDb(STUDENT_APPLICANT);
  const thirdDb = authedDb(STUDENT_THIRD);

  // Create open 2-seat project
  const createBatch = ownerDb.batch();
  createBatch.set(ownerDb.collection("projects").doc("proj_rejoin_rem"), projectDoc(STUDENT_OWNER, { teamSize: 2, filledSeats: 1 }));
  createBatch.set(ownerDb.collection("projects").doc("proj_rejoin_rem").collection("members").doc(STUDENT_OWNER), ownerMemberDoc("proj_rejoin_rem", STUDENT_OWNER));
  await assertSucceeds(createBatch.commit());

  const reqId = `proj_rejoin_rem_${STUDENT_APPLICANT}`;
  await assertSucceeds(
    applicantDb.collection("joinRequests").doc(reqId).set(
      joinRequestDoc("proj_rejoin_rem", STUDENT_OWNER, STUDENT_APPLICANT)
    )
  );
  const accept1 = ownerDb.batch();
  accept1.update(ownerDb.collection("projects").doc("proj_rejoin_rem"), {
    filledSeats: 2,
    memberUids: [STUDENT_OWNER, STUDENT_APPLICANT],
    status: "full",
    lastJoinedMemberId: STUDENT_APPLICANT,
    updatedAt: pastTime(),
  });
  accept1.set(ownerDb.collection("projects").doc("proj_rejoin_rem").collection("members").doc(STUDENT_APPLICANT), {
    projectId: "proj_rejoin_rem",
    projectOwnerId: STUDENT_OWNER,
    userId: STUDENT_APPLICANT,
    fullName: "Applicant Student",
    memberRole: "member",
    assignedRole: "Android Dev",
    joinRequestId: reqId,
    joinedAt: pastTime(),
  });
  accept1.update(ownerDb.collection("joinRequests").doc(reqId), {
    status: "accepted",
    updatedAt: pastTime(),
  });
  await assertSucceeds(accept1.commit());

  // Owner removes member atomically
  const removeBatch = ownerDb.batch();
  removeBatch.update(ownerDb.collection("projects").doc("proj_rejoin_rem"), {
    filledSeats: 1,
    memberUids: [STUDENT_OWNER],
    status: "open",
    lastRemovedMemberId: STUDENT_APPLICANT,
    updatedAt: pastTime(),
  });
  removeBatch.delete(ownerDb.collection("projects").doc("proj_rejoin_rem").collection("members").doc(STUDENT_APPLICANT));
  await assertSucceeds(removeBatch.commit());

  // Wrong user cannot resubmit the removed member's accepted joinRequest
  await assertFails(
    thirdDb.collection("joinRequests").doc(reqId).update({
      status: "pending",
      pitchNote: "Not my request",
      updatedAt: pastTime(),
    })
  );

  // If project becomes full via another member, removed member cannot reapply
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("projects").doc("proj_rejoin_rem").update({
      filledSeats: 2,
      memberUids: [STUDENT_OWNER, STUDENT_THIRD],
      status: "full",
    });
  });
  await assertFails(
    applicantDb.collection("joinRequests").doc(reqId).update({
      status: "pending",
      requestedRole: "Android Dev",
      updatedAt: pastTime(),
    })
  );

  // Once a seat opens again, removed member CAN reapply and rejoin
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("projects").doc("proj_rejoin_rem").update({
      filledSeats: 1,
      memberUids: [STUDENT_OWNER],
      status: "open",
    });
  });
  await assertSucceeds(
    applicantDb.collection("joinRequests").doc(reqId).update({
      status: "pending",
      applicantName: "Applicant Student",
      requestedRole: "Android Dev",
      pitchNote: "Reapplying after seat reopened.",
      updatedAt: pastTime(),
    })
  );

  const accept2 = ownerDb.batch();
  accept2.update(ownerDb.collection("projects").doc("proj_rejoin_rem"), {
    filledSeats: 2,
    memberUids: [STUDENT_OWNER, STUDENT_APPLICANT],
    status: "full",
    lastJoinedMemberId: STUDENT_APPLICANT,
    updatedAt: pastTime(),
  });
  accept2.set(ownerDb.collection("projects").doc("proj_rejoin_rem").collection("members").doc(STUDENT_APPLICANT), {
    projectId: "proj_rejoin_rem",
    projectOwnerId: STUDENT_OWNER,
    userId: STUDENT_APPLICANT,
    fullName: "Applicant Student",
    memberRole: "member",
    assignedRole: "Android Dev",
    joinRequestId: reqId,
    joinedAt: pastTime(),
  });
  accept2.update(ownerDb.collection("joinRequests").doc(reqId), {
    status: "accepted",
    updatedAt: pastTime(),
  });
  await assertSucceeds(accept2.commit());
});

test("Bug 2: Rename profile then update an existing task without changing assignee", async () => {
  await seedUsers();
  await seedProjectWithMembersAndMentor("proj_rename_task", null);

  const ownerDb = authedDb(STUDENT_OWNER);
  const memberDb = authedDb(STUDENT_APPLICANT);

  // Create task assigned to "Applicant Student"
  await assertSucceeds(
    ownerDb.collection("tasks").doc("t_ren").set(
      taskDoc("proj_rename_task", STUDENT_OWNER, STUDENT_APPLICANT)
    )
  );

  // Assignee renames their profile
  await assertSucceeds(
    memberDb.collection("users").doc(STUDENT_APPLICANT).update({
      fullName: "Applicant Renamed",
      updatedAt: pastTime(),
    })
  );

  // Updating task status WITHOUT changing assignee succeeds even though stored assigneeName is old
  await assertSucceeds(
    memberDb.collection("tasks").doc("t_ren").update({
      status: "in_progress",
      evidenceLink: "https://github.com/example/repo/pull/2",
      updatedAt: pastTime(),
    })
  );

  // Sending the unchanged assigneeId + unchanged old assigneeName also succeeds
  await assertSucceeds(
    ownerDb.collection("tasks").doc("t_ren").update({
      title: "Updated title",
      assigneeId: STUDENT_APPLICANT,
      assigneeName: "Applicant Student",
      status: "done",
      updatedAt: pastTime(),
    })
  );

  // Changing assigneeName to a spoofed name that doesn't match the new profile name FAILS
  await assertFails(
    ownerDb.collection("tasks").doc("t_ren").update({
      assigneeId: STUDENT_APPLICANT,
      assigneeName: "Wrong Name",
      updatedAt: pastTime(),
    })
  );

  // Changing assigneeName to the new canonical profile name SUCCEEDS
  await assertSucceeds(
    ownerDb.collection("tasks").doc("t_ren").update({
      assigneeId: STUDENT_APPLICANT,
      assigneeName: "Applicant Renamed",
      updatedAt: pastTime(),
    })
  );
});

test("Bug 2: Rename profile then accept an older pending application using current profile name", async () => {
  await seedUsers();
  await seedProjectWithMembersAndMentor("proj_rename_acc", null);

  const ownerDb = authedDb(STUDENT_OWNER);
  const thirdDb = authedDb(STUDENT_THIRD);

  // Third student applies with their original name "Third Student"
  const reqId = `proj_rename_acc_${STUDENT_THIRD}`;
  await assertSucceeds(
    thirdDb.collection("joinRequests").doc(reqId).set(
      joinRequestDoc("proj_rename_acc", STUDENT_OWNER, STUDENT_THIRD, { applicantName: "Third Student" })
    )
  );

  // Third student renames their profile before the owner reviews the application
  await assertSucceeds(
    thirdDb.collection("users").doc(STUDENT_THIRD).update({
      fullName: "Third Renamed",
      updatedAt: pastTime(),
    })
  );

  // Accepting with the stale name fails
  const staleAccept = ownerDb.batch();
  staleAccept.update(ownerDb.collection("projects").doc("proj_rename_acc"), {
    filledSeats: 3,
    memberUids: [STUDENT_OWNER, STUDENT_APPLICANT, STUDENT_THIRD],
    status: "full",
    lastJoinedMemberId: STUDENT_THIRD,
    updatedAt: pastTime(),
  });
  staleAccept.set(ownerDb.collection("projects").doc("proj_rename_acc").collection("members").doc(STUDENT_THIRD), {
    projectId: "proj_rename_acc",
    projectOwnerId: STUDENT_OWNER,
    userId: STUDENT_THIRD,
    fullName: "Third Student",
    memberRole: "member",
    assignedRole: "Android Dev",
    joinRequestId: reqId,
    joinedAt: pastTime(),
  });
  staleAccept.update(ownerDb.collection("joinRequests").doc(reqId), {
    status: "accepted",
    updatedAt: pastTime(),
  });
  await assertFails(staleAccept.commit());

  // Accepting using the applicant's current profile name "Third Renamed" succeeds
  const currentAccept = ownerDb.batch();
  currentAccept.update(ownerDb.collection("projects").doc("proj_rename_acc"), {
    filledSeats: 3,
    memberUids: [STUDENT_OWNER, STUDENT_APPLICANT, STUDENT_THIRD],
    status: "full",
    lastJoinedMemberId: STUDENT_THIRD,
    updatedAt: pastTime(),
  });
  currentAccept.set(ownerDb.collection("projects").doc("proj_rename_acc").collection("members").doc(STUDENT_THIRD), {
    projectId: "proj_rename_acc",
    projectOwnerId: STUDENT_OWNER,
    userId: STUDENT_THIRD,
    fullName: "Third Renamed",
    memberRole: "member",
    assignedRole: "Android Dev",
    joinRequestId: reqId,
    joinedAt: pastTime(),
  });
  currentAccept.update(ownerDb.collection("joinRequests").doc(reqId), {
    status: "accepted",
    updatedAt: pastTime(),
  });
  await assertSucceeds(currentAccept.commit());
});

test("joinRequests: student can get() a missing request then create it; unrelated user cannot read it", async () => {
  await seedUsers();
  await seedProjectWithMembersAndMentor("proj_get_join", null);

  const thirdDb = authedDb(STUDENT_THIRD);
  const fourthUid = "student_fourth";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(fourthUid).set(studentProfile(fourthUid, "Fourth Student"));
  });
  const fourthDb = authedDb(fourthUid);

  const reqRef = thirdDb.collection("joinRequests").doc(`proj_get_join_${STUDENT_THIRD}`);
  const missingSnap = await assertSucceeds(reqRef.get());
  if (missingSnap.exists) {
    throw new Error("Expected joinRequest not to exist before create");
  }

  await assertSucceeds(
    reqRef.set(
      joinRequestDoc("proj_get_join", STUDENT_OWNER, STUDENT_THIRD, { applicantName: "Third Student" })
    )
  );

  // Unrelated student cannot read existing request
  await assertFails(fourthDb.collection("joinRequests").doc(`proj_get_join_${STUDENT_THIRD}`).get());
});

test("mentorRequests: student can get() a missing request then create it; unrelated user cannot read it", async () => {
  await seedUsers();
  await seedProjectWithMembersAndMentor("proj_get_mentor", null);

  const ownerDb = authedDb(STUDENT_OWNER);
  const thirdDb = authedDb(STUDENT_THIRD);

  const reqRef = ownerDb.collection("mentorRequests").doc(`proj_get_mentor_${MENTOR_APPROVED}`);
  const missingSnap = await assertSucceeds(reqRef.get());
  if (missingSnap.exists) {
    throw new Error("Expected mentorRequest not to exist before create");
  }

  await assertSucceeds(
    reqRef.set(mentorRequestDoc("proj_get_mentor", STUDENT_OWNER, MENTOR_APPROVED))
  );

  // Unrelated student cannot read existing request
  await assertFails(thirdDb.collection("mentorRequests").doc(`proj_get_mentor_${MENTOR_APPROVED}`).get());
});




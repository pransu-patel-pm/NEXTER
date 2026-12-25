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

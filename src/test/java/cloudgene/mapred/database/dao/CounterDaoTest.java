package cloudgene.mapred.database.dao;

import cloudgene.mapred.TestApplication;
import cloudgene.mapred.core.User;
import cloudgene.mapred.database.util.Database;
import cloudgene.mapred.jobs.CloudgeneJob;
import cloudgene.mapred.util.HashUtil;
import org.apache.commons.dbcp.BasicDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class CounterDaoTest {

	private UserDao userDao;
	private JobDao jobDao;
	private JobValueDao valueDao;
	private CounterDao counterDao;

	@BeforeEach
	public void setup() throws Exception {
		TestApplication application = new TestApplication();
		Database db = application.getDatabase();

		userDao = new UserDao(db);
		jobDao = new JobDao(db);
		valueDao = new JobValueDao(db);
		counterDao = new CounterDao(db);
	}

	@Test
	public void testInsertAndGetSum() {
		Map<String, Long> observed;
		boolean success;

		CloudgeneJob dummyJob = new CloudgeneJob();
		dummyJob.setId("DummyJob-CounterDaoTest-testInsertAndGetAll");

		// Counter DAO starts empty.
		observed = counterDao.getSum();
		assertNotNull(observed);
		assertEquals(Map.of(), observed);

		// On first insert, we only see the same key-value pair again.
		success = counterDao.insert("hawk-sightings", 2L, dummyJob);
		assertTrue(success);

		observed = counterDao.getSum();
		assertNotNull(observed);
		assertEquals(Map.of("hawk-sightings", 2L), observed);

		// Same if we add a different key: we see both keys and their original values.
		success = counterDao.insert("early-lunches", 1L, dummyJob);
		assertTrue(success);

		observed = counterDao.getSum();
		assertNotNull(observed);
		assertEquals(
				Map.of(
						"hawk-sightings", 2L,
						"early-lunches", 1L),
				observed);

		// If we add again to an existing key, we get the SUM of all inserted values.
		success = counterDao.insert("hawk-sightings", 3L, dummyJob);
		assertTrue(success);

		observed = counterDao.getSum();
		assertNotNull(observed);
		assertEquals(
				Map.of(
						"hawk-sightings", 5L,
						"early-lunches", 1L),
				observed);
	}

	@Test
	public void testGetByUserAndGetAll() {
		Map<String, Map<String, CounterDao.Stats>> observed;
		boolean success;

		// First we need two distinct users recorded on the DB.

		User alice = new User();
		alice.setUsername("alice");
		alice.setPassword(HashUtil.hashPassword("AliceAlice123$%^"));

		success = userDao.insert(alice);
		assertTrue(success);

		User bob = new User();
		bob.setUsername("bob");
		bob.setPassword(HashUtil.hashPassword("BobBob987^%$"));

		success = userDao.insert(bob);
		assertTrue(success);

		User claire = new User();
		claire.setUsername("claire");
		claire.setPassword(HashUtil.hashPassword("ClaireClaire546:^D"));

		success = userDao.insert(claire);
		assertTrue(success);

		// Now we need a dummy job per user recorded on the DB.

		CloudgeneJob aliceJob = new CloudgeneJob();
		aliceJob.setId("alice-job");
		aliceJob.setUser(alice);

		success = jobDao.insert(aliceJob);
		assertTrue(success);

		CloudgeneJob bobJob = new CloudgeneJob();
		bobJob.setId("bob-job");
		bobJob.setUser(bob);

		success = jobDao.insert(bobJob);
		assertTrue(success);

		// Finally we need some counters per user in the DB.

		success = counterDao.insert("alice", 1, aliceJob);
		assertTrue(success);
		success = counterDao.insert("both", 2, aliceJob);
		assertTrue(success);

		success = counterDao.insert("bob", 3, bobJob);
		assertTrue(success);
		success = counterDao.insert("both", 4, bobJob);
		assertTrue(success);

		// getAll() gets all the information in one.

		observed = counterDao.getAll();
		assertEquals(
				Map.of("unassigned", Map.of(
						"alice", new CounterDao.Stats("unassigned", "alice", 1L, 1L, 1.0D),
						"bob", new CounterDao.Stats("unassigned", "bob", 1L, 3L, 3.0D),
						"both", new CounterDao.Stats("unassigned", "both", 2L, 6L, 3.0D))),
				observed);

		// getByUser() only reads the data from one user.

		observed = counterDao.getByUser(alice);
		assertEquals(
				Map.of("unassigned", Map.of(
						"alice", new CounterDao.Stats("unassigned", "alice", 1L, 1L, 1.0D),
						"both", new CounterDao.Stats("unassigned", "both", 1L, 2L, 2.0D))),
				observed);

		observed = counterDao.getByUser(bob);
		assertEquals(
				Map.of("unassigned", Map.of(
						"bob", new CounterDao.Stats("unassigned", "bob", 1L, 3L, 3.0D),
						"both", new CounterDao.Stats("unassigned", "both", 1L, 4L, 4.0D))),
				observed);

		observed = counterDao.getByUser(claire);
		assertEquals(Map.of(), observed);

		// We're returning sums and means over the names:

		success = counterDao.insert("alice", 5, aliceJob);
		assertTrue(success);

		success = counterDao.insert("alice", 6, aliceJob);
		assertTrue(success);

		success = counterDao.insert("both", 7, aliceJob);
		assertTrue(success);

		success = counterDao.insert("bob", 8, bobJob);
		assertTrue(success);

		success = counterDao.insert("both", 9, bobJob);
		assertTrue(success);

		// All:

		observed = counterDao.getAll();
		assertEquals(
				Map.of("unassigned", Map.of(
						"alice", new CounterDao.Stats("unassigned", "alice", 3L, 12L, 4.0D),
						"bob", new CounterDao.Stats("unassigned", "bob", 2L, 11L, 5.5D),
						"both", new CounterDao.Stats("unassigned", "both", 4L, 22L, 5.5D))),
				observed);

		// By user:

		observed = counterDao.getByUser(alice);
		assertEquals(
				Map.of("unassigned", Map.of(
						"alice", new CounterDao.Stats("unassigned", "alice", 3L, 12L, 4.0D),
						"both", new CounterDao.Stats("unassigned", "both", 2L, 9L, 4.5D))),
				observed);

		observed = counterDao.getByUser(bob);
		assertEquals(
				Map.of("unassigned", Map.of(
						"bob", new CounterDao.Stats("unassigned", "bob", 2L, 11L, 5.5D),
						"both", new CounterDao.Stats("unassigned", "both", 2L, 13L, 6.5D))),
				observed);

		observed = counterDao.getByUser(claire);
		assertEquals(Map.of(), observed);
	}

	// NOTE(Marc): Sadly, this test is likely to pass in H2 even with the old query,
	//             while it would fail in MySQL / MariaDB.
	@Test
	public void testAppIdRegression() {
		// This time, let's use a default test user.
		boolean success;
		Map<String, Map<String, CounterDao.Stats>> observed;

		User user = userDao.findByUsername("user");
		assertNotNull(user);

		List<String> versions = List.of("0.1.0", "2.7.18", "3.14.15");
		for (int i = 0; i < versions.size(); i += 1) {
			String version = versions.get(i);

			CloudgeneJob job = new CloudgeneJob();
			job.setId("job-" + (i + 1));
			job.setUser(user);
			job.setApplication("Hi There " + version);
			job.setApplicationId("hi-there@" + version);

			success = jobDao.insert(job);
			assertTrue(success);

			success = valueDao.insert("application", "hi-there", job);
			assertTrue(success);

			success = counterDao.insert("take-two", 2, job);
			assertTrue(success);
		}

		observed = counterDao.getAll();
		assertEquals(
				Map.of("hi-there", Map.of(
						"take-two", new CounterDao.Stats("hi-there", "take-two", 3L, 6L, 2.0D))),
				observed);
	}

	@Test
	public void testBasicErrorHandling() throws SQLException {
		// Set up mock DB that always fails
		Database db = mock(Database.class);
		BasicDataSource dataSource = mock(BasicDataSource.class);

		when(db.getDataSource()).thenReturn(dataSource);
		when(dataSource.getConnection()).thenThrow(new SQLException("Test failure"));

		CounterDao alwaysFails = new CounterDao(db);

		// Helper objects
		User alice = new User();
		alice.setUsername("alice");
		alice.setPassword(HashUtil.hashPassword("AliceAlice123$%^"));

		CloudgeneJob job = new CloudgeneJob();
		job.setId("job-123");
		job.setUser(alice);

		// insert()
		boolean success = alwaysFails.insert("my-counter", 999L, job);
		assertFalse(success);

		// getSum()
		Map<String, Long> nope = alwaysFails.getSum();
		assertEquals(Map.of(), nope);

		// getAll()
		Map<String, Map<String, CounterDao.Stats>> noWay = alwaysFails.getAll();
		assertEquals(Map.of(), noWay);

		// getByUser()
		Map<String, Map<String, CounterDao.Stats>> nein = alwaysFails.getByUser(alice);
		assertEquals(Map.of(), nein);
	}
}

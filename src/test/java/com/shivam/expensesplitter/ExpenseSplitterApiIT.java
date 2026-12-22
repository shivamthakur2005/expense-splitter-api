package com.shivam.expensesplitter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.jayway.jsonpath.JsonPath;

import jakarta.persistence.EntityManagerFactory;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Runs the whole API against a real MySQL database in Docker. */
@SpringBootTest(properties = {
		"app.jwt.secret=test-only-secret-that-is-long-enough-for-hs256",
		"spring.jpa.properties.hibernate.generate_statistics=true"
})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ExpenseSplitterApiIT {

	private static final String PASSWORD = "correct-horse";

	private record TestUser(long id, String email, String token) {
	}

	@Autowired
	private MockMvc mvc;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	private TestUser asha;
	private TestUser ravi;
	private TestUser meera;
	private TestUser outsider;
	private long groupId;

	@BeforeEach
	void createGroupOfThree() throws Exception {
		asha = newUser("Asha");
		ravi = newUser("Ravi");
		meera = newUser("Meera");
		outsider = newUser("Outsider");
		groupId = id(send(asha, post("/api/groups"), "{\"name\":\"Goa trip\"}").andExpect(status().isCreated()));
		addMember(ravi).andExpect(status().isCreated());
		addMember(meera).andExpect(status().isCreated());
	}

	// --- Auth ---

	@Test
	void requestsWithoutAValidTokenGet401() throws Exception {
		mvc.perform(get("/api/groups")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/groups").header("Authorization", "Bearer " + asha.token() + "x"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void publicPagesNeedNoToken() throws Exception {
		mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
		mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
				.andExpect(jsonPath("$.paths['/api/groups/{groupId}/settle-up']").exists());
		for (String page : List.of("/", "/index.html", "/app.js", "/styles.css", "/favicon.svg")) {
			mvc.perform(get(page)).andExpect(status().isOk())
					.andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")));
		}
	}

	@Test
	void emailsAreUniqueWhateverTheirCase() throws Exception {
		send(null, post("/api/auth/register"), registerBody("Copy", asha.email().toUpperCase()))
				.andExpect(status().isConflict());
	}

	@Test
	void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
		String expected = "Email or password is incorrect";
		send(null, post("/api/auth/login"), loginBody(asha.email(), "wrong-password"))
				.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.detail").value(expected));
		send(null, post("/api/auth/login"), loginBody("nobody@example.com", PASSWORD))
				.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.detail").value(expected));
	}

	@Test
	void repeatedWrongPasswordsAreBlocked() throws Exception {
		for (int i = 0; i < 5; i++) {
			send(null, post("/api/auth/login"), loginBody(asha.email(), "wrong-password"))
					.andExpect(status().isUnauthorized());
		}
		send(null, post("/api/auth/login"), loginBody(asha.email(), PASSWORD)).andExpect(status().isTooManyRequests());
		send(null, post("/api/auth/login"), loginBody(ravi.email(), PASSWORD)).andExpect(status().isOk());
	}

	@Test
	void invalidInputListsEachBadField() throws Exception {
		send(null, post("/api/auth/register"), "{\"name\":\"\",\"email\":\"nope\",\"password\":\"short\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors.name").exists())
				.andExpect(jsonPath("$.errors.email").exists())
				.andExpect(jsonPath("$.errors.password").exists());
	}

	@Test
	void passwordsOverBcryptsByteLimitAreRejected() throws Exception {
		String longInBytes = "\u0939".repeat(30); // 30 characters but 90 bytes
		send(null, post("/api/auth/register"), "{\"name\":\"X\",\"email\":\"" + UUID.randomUUID()
				+ "@example.com\",\"password\":\"" + longInBytes + "\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("Password is too long"));
	}

	// --- Groups ---

	@Test
	void outsidersAreKeptOutOfEveryGroupEndpoint() throws Exception {
		String base = "/api/groups/" + groupId;
		send(outsider, get(base), null).andExpect(status().isForbidden());
		send(outsider, get(base + "/expenses"), null).andExpect(status().isForbidden());
		send(outsider, get(base + "/balances"), null).andExpect(status().isForbidden());
		send(outsider, get(base + "/settlements"), null).andExpect(status().isForbidden());
		send(outsider, get(base + "/settle-up"), null).andExpect(status().isForbidden());
		send(outsider, post(base + "/members"), "{\"email\":\"" + outsider.email() + "\"}")
				.andExpect(status().isForbidden());
		send(outsider, post(base + "/expenses"), equalExpense("10.00")).andExpect(status().isForbidden());
		send(outsider, delete(base + "/expenses/1"), null).andExpect(status().isForbidden());
		send(outsider, post(base + "/settlements"), payment(ravi, asha, "1.00")).andExpect(status().isForbidden());
		send(outsider, get("/api/groups"), null).andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void membersSeeTheGroupAndWhoIsInIt() throws Exception {
		send(meera, get("/api/groups/" + groupId), null).andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Goa trip"))
				.andExpect(jsonPath("$.members[*].name").value(equalTo(List.of("Asha", "Ravi", "Meera"))));
		addMember(ravi).andExpect(status().isConflict());
		send(asha, get("/api/groups/999999"), null).andExpect(status().isNotFound());
	}

	// --- Expenses ---

	@Test
	void equalSplitAddsUpAndBalancesSumToZero() throws Exception {
		addExpense(asha, equalExpense("100.00")).andExpect(status().isCreated())
				.andExpect(jsonPath("$.shares[*].amount").value(equalTo(List.of(33.34, 33.33, 33.33))));
		assertBalances("66.66", "-33.33", "-33.33");
	}

	@Test
	void exactAndPercentageSplitsAreStoredCorrectly() throws Exception {
		addExpense(ravi, expense(ravi, "100.00", "EXACT", "70", "30")).andExpect(status().isCreated());
		assertBalances("-70.00", "70.00", "0.00");
		addExpense(meera, expense(meera, "200.00", "PERCENTAGE", "50", "25.5", "24.5")).andExpect(status().isCreated());
		assertBalances("-170.00", "19.00", "151.00");
	}

	@Test
	void badExpensesAreRejectedAndNothingIsSaved() throws Exception {
		addExpense(asha, equalExpense("0")).andExpect(status().isBadRequest());
		addExpense(asha, equalExpense("-5")).andExpect(status().isBadRequest());
		addExpense(asha, equalExpense("10.001")).andExpect(status().isBadRequest());
		addExpense(asha, expense(asha, "100.00", "EXACT", "70", "20")).andExpect(status().isBadRequest());
		addExpense(asha, expense(asha, "100.00", "RANDOM", "70", "30")).andExpect(status().isBadRequest());
		addExpense(asha, expense(outsider, "100.00", "EXACT", "70", "30")).andExpect(status().isBadRequest());
		String duplicate = "{\"description\":\"x\",\"amount\":10,\"paidByUserId\":" + asha.id()
				+ ",\"splitType\":\"EQUAL\",\"participants\":[{\"userId\":" + ravi.id() + "},{\"userId\":" + ravi.id()
				+ "}]}";
		addExpense(asha, duplicate).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail", containsString("listed twice")));

		send(asha, get(expensesUrl()), null).andExpect(jsonPath("$.totalItems").value(0));
	}

	@Test
	void expensesArePagedNewestFirst() throws Exception {
		for (int i = 1; i <= 3; i++) {
			addExpense(asha, equalExpense(i + "0.00"));
		}
		send(ravi, get(expensesUrl() + "?page=0&size=2"), null).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].amount").value(equalTo(List.of(30.0, 20.0))))
				.andExpect(jsonPath("$.totalItems").value(3))
				.andExpect(jsonPath("$.totalPages").value(2));
		send(ravi, get(expensesUrl() + "?size=1000"), null).andExpect(status().isBadRequest());
	}

	@Test
	void listingMoreExpensesDoesNotRunMoreQueries() throws Exception {
		addExpense(asha, equalExpense("10.00"));
		addExpense(ravi, equalExpense("10.00"));
		long queriesForTwo = countQueries();
		for (int i = 0; i < 10; i++) {
			addExpense(asha, equalExpense("10.00"));
		}
		assertThat(countQueries()).isPositive().isEqualTo(queriesForTwo);
	}

	@Test
	void onlyThePersonWhoAddedOrPaidCanDelete() throws Exception {
		long expenseId = id(addExpense(asha, equalExpense("90.00")));
		String url = expensesUrl() + "/" + expenseId;
		send(ravi, delete(url), null).andExpect(status().isForbidden());

		long otherGroup = id(send(asha, post("/api/groups"), "{\"name\":\"Other\"}"));
		send(asha, delete("/api/groups/" + otherGroup + "/expenses/" + expenseId), null)
				.andExpect(status().isNotFound());

		send(asha, delete(url), null).andExpect(status().isNoContent());
		assertBalances("0.00", "0.00", "0.00");
	}

	// --- Settle-up ---

	@Test
	void followingTheSuggestedPaymentsClearsTheGroup() throws Exception {
		addExpense(asha, equalExpense("100.00"));
		addExpense(ravi, expense(ravi, "50.00", "EXACT", "10", "15", "25"));

		String json = send(asha, get(groupUrl("/settle-up")), null).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		List<Integer> from = JsonPath.read(json, "$[*].from.id");
		List<Integer> to = JsonPath.read(json, "$[*].to.id");
		List<Number> amounts = JsonPath.read(json, "$[*].amount");
		assertThat(from).isNotEmpty().hasSizeLessThanOrEqualTo(2);
		for (int i = 0; i < from.size(); i++) {
			send(userWithId(from.get(i)), post(groupUrl("/settlements")), "{\"fromUserId\":" + from.get(i)
					+ ",\"toUserId\":" + to.get(i) + ",\"amount\":" + amounts.get(i) + "}")
					.andExpect(status().isCreated());
		}

		assertBalances("0.00", "0.00", "0.00");
		send(asha, get(groupUrl("/settle-up")), null).andExpect(jsonPath("$", hasSize(0)));
	}

	@Test
	void paymentsCannotExceedTheDebtOrBeRecordedByOthers() throws Exception {
		addExpense(asha, equalExpense("90.00"));
		String url = groupUrl("/settlements");
		send(ravi, post(url), payment(ravi, asha, "30.01")).andExpect(status().isConflict());
		send(asha, post(url), payment(asha, ravi, "1.00")).andExpect(status().isConflict());
		send(meera, post(url), payment(ravi, asha, "30.00")).andExpect(status().isForbidden());
		send(ravi, post(url), payment(ravi, ravi, "1.00")).andExpect(status().isBadRequest());
		send(ravi, post(url), payment(ravi, asha, "10.00")).andExpect(status().isCreated());
		assertBalances("50.00", "-20.00", "-30.00");
		send(meera, get(url), null).andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].from.name").value("Ravi"))
				.andExpect(jsonPath("$[0].amount").value(10.0));
	}

	@Test
	void theSamePaymentSentTwiceAtOnceIsRecordedOnlyOnce() throws Exception {
		addExpense(asha, equalExpense("90.00"));
		CountDownLatch start = new CountDownLatch(1);
		Callable<Integer> pay = () -> {
			start.await();
			return send(ravi, post(groupUrl("/settlements")), payment(ravi, asha, "30.00"))
					.andReturn().getResponse().getStatus();
		};
		try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
			Future<Integer> first = pool.submit(pay);
			Future<Integer> second = pool.submit(pay);
			start.countDown();
			assertThat(List.of(first.get(), second.get())).containsExactlyInAnyOrder(201, 409);
		}
		assertBalances("30.00", "0.00", "-30.00");
	}

	// --- Helpers ---

	private TestUser newUser(String name) throws Exception {
		String email = name.toLowerCase() + "-" + UUID.randomUUID() + "@example.com";
		long id = id(send(null, post("/api/auth/register"), registerBody(name, email)).andExpect(status().isCreated()));
		String login = send(null, post("/api/auth/login"), loginBody(email, PASSWORD)).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return new TestUser(id, email, JsonPath.read(login, "$.accessToken"));
	}

	private TestUser userWithId(long id) {
		return List.of(asha, ravi, meera).stream().filter(user -> user.id() == id).findFirst().orElseThrow();
	}

	private ResultActions send(TestUser user, MockHttpServletRequestBuilder request, String body) throws Exception {
		if (user != null) {
			request.header("Authorization", "Bearer " + user.token());
		}
		if (body != null) {
			request.contentType(MediaType.APPLICATION_JSON).content(body);
		}
		return mvc.perform(request);
	}

	private ResultActions addMember(TestUser user) throws Exception {
		return send(asha, post(groupUrl("/members")), "{\"email\":\"" + user.email() + "\"}");
	}

	private ResultActions addExpense(TestUser user, String body) throws Exception {
		return send(user, post(expensesUrl()), body);
	}

	private void assertBalances(String ashaNet, String raviNet, String meeraNet) throws Exception {
		send(asha, get(groupUrl("/balances")), null).andExpect(status().isOk())
				.andExpect(jsonPath("$[*].net").value(equalTo(List.of(
						Double.valueOf(ashaNet), Double.valueOf(raviNet), Double.valueOf(meeraNet)))));
	}

	private long countQueries() throws Exception {
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.clear();
		send(asha, get(expensesUrl()), null).andExpect(status().isOk());
		return statistics.getPrepareStatementCount();
	}

	private String groupUrl(String path) {
		return "/api/groups/" + groupId + path;
	}

	private String expensesUrl() {
		return groupUrl("/expenses");
	}

	private String equalExpense(String amount) {
		return expense(asha, amount, "EQUAL", null, null, null);
	}

	/** Values go to Asha, Ravi and Meera, in that order. */
	private String expense(TestUser payer, String amount, String type, String... values) {
		List<TestUser> people = List.of(asha, ravi, meera);
		StringBuilder participants = new StringBuilder();
		for (int i = 0; i < values.length; i++) {
			participants.append(i == 0 ? "" : ",").append("{\"userId\":").append(people.get(i).id())
					.append(",\"value\":").append(values[i]).append("}");
		}
		return "{\"description\":\"Dinner\",\"amount\":" + amount + ",\"paidByUserId\":" + payer.id()
				+ ",\"splitType\":\"" + type + "\",\"participants\":[" + participants + "]}";
	}

	private static String payment(TestUser from, TestUser to, String amount) {
		return "{\"fromUserId\":" + from.id() + ",\"toUserId\":" + to.id() + ",\"amount\":" + amount + "}";
	}

	private static String registerBody(String name, String email) {
		return "{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}";
	}

	private static String loginBody(String email, String password) {
		return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
	}

	private static long id(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}
}

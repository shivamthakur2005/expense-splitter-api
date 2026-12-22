// The website. It only talks to the public API, the same one documented in Swagger.

const main = document.getElementById("main");
const PAGE_SIZE = 20;

// --- Session: kept for this browser tab only ---

const session = {
	get() {
		return JSON.parse(sessionStorage.getItem("session"));
	},
	set(value) {
		sessionStorage.setItem("session", JSON.stringify(value));
	},
	clear() {
		sessionStorage.removeItem("session");
	},
};

// --- API ---

async function api(method, path, body) {
	const headers = {};
	const current = session.get();
	if (current) headers.Authorization = `Bearer ${current.token}`;
	if (body) headers["Content-Type"] = "application/json";

	let response;
	try {
		response = await fetch(`/api${path}`, { method, headers, body: body && JSON.stringify(body) });
	} catch {
		throw new Error("Could not reach the server. Check your connection and try again.");
	}
	const text = await response.text();
	const data = text ? JSON.parse(text) : null;
	if (response.ok) return data;

	if (response.status === 401 && current) {
		session.clear();
		render();
		throw new Error("You were signed out. Please log in again.");
	}
	const fields = Object.entries(data?.errors ?? {}).map(([name, message]) => `${name} ${message}`);
	throw new Error(fields.join(". ") || data?.detail || "Something went wrong. Please try again.");
}

async function logIn(email, password) {
	const result = await api("POST", "/auth/login", { email, password });
	session.set({ token: result.accessToken, user: result.user });
	location.hash = "#/";
	render();
}

// --- Small helpers ---

/** Creates an element. Text is always added as text, never as HTML, so names cannot inject code. */
function h(tag, props = {}, ...children) {
	const element = document.createElement(tag);
	for (const [key, value] of Object.entries(props)) {
		if (key.startsWith("on")) element.addEventListener(key.slice(2), value);
		else if (key in element) element[key] = value;
		else element.setAttribute(key, value);
	}
	element.append(...children.flat().filter((child) => child != null && child !== false));
	return element;
}

const rupees = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR" });
const money = (amount) => rupees.format(amount);
const date = (iso) => new Date(iso).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" });
const isMe = (user) => user.id === session.get()?.user.id;
const nameOf = (user) => (isMe(user) ? "You" : user.name);
/** Whole paise, because adding decimals like 0.1 + 0.2 is not exact. */
const toPaise = (value) => Math.round(Number(value) * 100);

let toastTimer;
function toast(message) {
	const box = document.getElementById("toast");
	box.textContent = message;
	clearTimeout(toastTimer);
	toastTimer = setTimeout(() => (box.textContent = ""), 4000);
}

/** Runs an action with its button disabled, so a double click cannot send it twice. */
async function busy(button, action, showError = toast) {
	button.disabled = true;
	try {
		await action();
	} catch (error) {
		showError(error.message);
	} finally {
		button.disabled = false;
	}
}

function field(label, props, hint) {
	return h("label", {}, label, hint && h("span", { className: "hint" }, ` ${hint}`), h("input", props));
}

/** A form that shows errors above its buttons. */
function form(content, submitLabel, onSubmit, onCancel) {
	const error = h("p", { className: "error", role: "alert" });
	const submit = h("button", { className: "primary", type: "submit" }, submitLabel);
	return h("form", {
		onsubmit(event) {
			event.preventDefault();
			error.textContent = "";
			busy(submit, () => onSubmit(event.target.elements), (message) => (error.textContent = message));
		},
	}, content, error, onCancel
		? h("div", { className: "actions" }, h("button", { type: "button", onclick: onCancel }, "Cancel"), submit)
		: submit);
}

function openDialog(title, content, submitLabel, onSubmit) {
	const heading = h("h2", { id: "dialog-title" }, title);
	const dialog = h("dialog", { "aria-labelledby": "dialog-title", onclose: () => dialog.remove() }, heading);
	dialog.append(form(content, submitLabel, async (elements) => {
		await onSubmit(elements);
		dialog.close();
	}, () => dialog.close()));
	document.body.append(dialog);
	dialog.showModal();
}

const empty = (title, text, action) => h("div", { className: "empty" }, h("strong", {}, title), text, action && h("div", {}, action));

// --- Pages ---

function welcomePage() {
	const box = h("div", {});
	const show = (creating) => {
		const tab = (label, value) =>
			h("button", { type: "button", "aria-pressed": String(creating === value), onclick: () => show(value) }, label);
		box.replaceChildren(
			h("div", { className: "tabs" }, tab("Log in", false), tab("Create account", true)),
			creating
				? form([
					field("Name", { name: "fullName", required: true, maxLength: 100, autocomplete: "name" }),
					field("Email", { name: "email", type: "email", required: true, maxLength: 255, autocomplete: "email" }),
					field("Password", { name: "password", type: "password", required: true, minLength: 8, maxLength: 72, autocomplete: "new-password" }, "at least 8 characters"),
				], "Create account", async (elements) => {
					const email = elements.email.value;
					const password = elements.password.value;
					await api("POST", "/auth/register", { name: elements.fullName.value, email, password });
					await logIn(email, password);
				})
				: form([
					field("Email", { name: "email", type: "email", required: true, autocomplete: "email" }),
					field("Password", { name: "password", type: "password", required: true, autocomplete: "current-password" }),
				], "Log in", (elements) => logIn(elements.email.value, elements.password.value)),
		);
	};
	show(false);
	return h("div", { className: "welcome" },
		h("div", {},
			h("h1", {}, "Split costs without the awkward maths"),
			h("p", { className: "lead" }, "Add what everyone paid. See who owes whom, and settle the whole group in a few payments.")),
		h("section", { className: "panel", "aria-label": "Your account" }, box));
}

async function groupsPage() {
	const groups = await api("GET", "/groups");
	const create = () => openDialog("New group", [
		field("Group name", { name: "groupName", required: true, maxLength: 100, autocomplete: "off" }, "a trip, a flat, an event"),
	], "Create group", async (elements) => {
		const group = await api("POST", "/groups", { name: elements.groupName.value });
		location.hash = `#/groups/${group.id}`;
	});
	return [
		h("div", { className: "page-head" },
			h("h1", {}, "Your groups"),
			groups.length > 0 && h("button", { className: "primary", onclick: create }, "New group")),
		groups.length === 0
			? h("div", { className: "panel" }, empty("No groups yet", "Create one, then add the people you share costs with.",
				h("button", { className: "primary", onclick: create }, "Create your first group")))
			: h("ul", { className: "group-list" }, groups.map((group) => h("li", {},
				h("a", { href: `#/groups/${group.id}` },
					h("strong", {}, group.name),
					h("span", { className: "muted small" }, `Created ${date(group.createdAt)}`))))),
	];
}

async function groupPage(id) {
	const base = `/groups/${id}`;
	const [group, balances, suggestions, payments, expenses] = await Promise.all([
		api("GET", base),
		api("GET", `${base}/balances`),
		api("GET", `${base}/settle-up`),
		api("GET", `${base}/settlements`),
		api("GET", `${base}/expenses?size=${PAGE_SIZE}`),
	]);
	const alone = group.members.length === 1;

	const addMember = () => openDialog("Add a member", [
		field("Their email", { name: "email", type: "email", required: true, autocomplete: "off" }, "they need an account first"),
	], "Add member", async (elements) => {
		const member = await api("POST", `${base}/members`, { email: elements.email.value });
		toast(`${member.name} joined the group`);
		render();
	});
	const addExpense = () => expenseDialog(base, group.members);

	return [
		h("a", { className: "back", href: "#/" }, "← All groups"),
		h("div", { className: "page-head" },
			h("div", {}, h("h1", {}, group.name),
				h("p", { className: "muted" }, group.members.map(nameOf).join(", "))),
			h("div", { className: "actions" },
				h("button", { className: alone ? "primary" : "", onclick: addMember }, "Add member"),
				h("button", { className: alone ? "" : "primary", onclick: addExpense }, "Add expense"))),
		h("div", { className: "columns" },
			h("div", { className: "stack" }, expensesPanel(base, expenses, alone), payments.length > 0 && paymentsPanel(payments)),
			h("div", { className: "stack side" }, settlePanel(base, suggestions, expenses.totalItems > 0), balancesPanel(balances))),
	];
}

function expensesPanel(base, firstPage, alone) {
	const list = h("ul", { className: "rows" }, firstPage.items.map((expense) => expenseRow(base, expense)));
	let page = 0;
	const more = h("button", {
		onclick: () => busy(more, async () => {
			const next = await api("GET", `${base}/expenses?size=${PAGE_SIZE}&page=${++page}`);
			list.append(...next.items.map((expense) => expenseRow(base, expense)));
			if (page + 1 >= next.totalPages) more.remove();
		}),
	}, "Show more");
	return h("section", { className: "panel" },
		h("header", {}, h("h2", {}, "Expenses")),
		firstPage.totalItems === 0
			? empty("Nothing added yet", alone ? "Add a member first, then your first shared expense." : "Add the first shared expense.")
			: list,
		firstPage.totalPages > 1 && more);
}

function expenseRow(base, expense) {
	const remove = h("button", {
		className: "quiet small",
		"aria-label": `Delete ${expense.description}`,
		onclick: () => openDialog("Delete this expense?",
			[h("p", {}, `“${expense.description}” (${money(expense.amount)}) will be removed and everyone's balance will change.`)],
			"Delete expense", async () => {
				await api("DELETE", `${base}/expenses/${expense.id}`);
				toast("Expense deleted");
				render();
			}),
	}, "Delete");
	const people = expense.shares.length === 1 ? "1 person" : `${expense.shares.length} people`;
	return h("li", {},
		h("div", { className: "line" }, h("strong", {}, expense.description), h("span", { className: "amount" }, money(expense.amount))),
		h("div", { className: "line" },
			h("span", { className: "muted small" }, `${nameOf(expense.paidBy)} paid on ${date(expense.createdAt)}`),
			(isMe(expense.paidBy) || isMe(expense.createdBy)) && remove),
		h("details", {}, h("summary", {}, `Split between ${people}`),
			h("ul", { className: "shares" }, expense.shares.map((share) =>
				h("li", { className: "line" }, h("span", {}, nameOf(share.user)), h("span", { className: "amount" }, money(share.amount)))))));
}

function settlePanel(base, suggestions, hasExpenses) {
	return h("section", { className: "panel settle" },
		h("header", {}, h("h2", {}, "Settle up")),
		suggestions.length === 0
			? h("p", { className: "muted" }, hasExpenses ? "All settled. Nobody owes anything." : "Payments will show up here once there are expenses.")
			: h("ul", { className: "rows" }, suggestions.map(({ from, to, amount }) => {
				const pay = h("button", {
					onclick: () => busy(pay, async () => {
						await api("POST", `${base}/settlements`, { fromUserId: from.id, toUserId: to.id, amount });
						toast("Payment recorded");
						render();
					}),
				}, "Mark as paid");
				return h("li", { className: "pay" },
					h("div", {},
						h("div", {}, isMe(from) ? "You pay " : `${from.name} pays `, h("strong", {}, isMe(to) ? "you" : to.name)),
						h("span", { className: "amount" }, money(amount))),
					(isMe(from) || isMe(to)) && pay);
			})));
}

function balancesPanel(balances) {
	const largest = Math.max(...balances.map((balance) => Math.abs(balance.net)));
	return h("section", { className: "panel" },
		h("header", {}, h("h2", {}, "Balances")),
		h("ul", { className: "rows" }, balances.map(({ user, net }) => {
			const fill = h("span", { className: net > 0 ? "get" : "owe" });
			fill.style.width = largest ? `${(Math.abs(net) / largest) * 50}%` : "0";
			const verb = net > 0 ? (isMe(user) ? "get back" : "gets back") : (isMe(user) ? "owe" : "owes");
			return h("li", {},
				h("div", { className: "line" }, h("span", {}, nameOf(user)),
					net === 0
						? h("span", { className: "muted" }, "settled")
						: h("span", { className: `amount ${net > 0 ? "plus" : "minus"}` }, `${verb} ${money(Math.abs(net))}`)),
				h("div", { className: "bar", "aria-hidden": "true" }, fill));
		})));
}

function paymentsPanel(payments) {
	return h("section", { className: "panel" },
		h("header", {}, h("h2", {}, "Payments made")),
		h("ul", { className: "rows" }, payments.map(({ from, to, amount, createdAt }) => h("li", { className: "line" },
			h("span", {}, `${nameOf(from)} paid ${isMe(to) ? "you" : to.name}`, h("span", { className: "muted small" }, ` on ${date(createdAt)}`)),
			h("span", { className: "amount" }, money(amount))))));
}

function expenseDialog(base, members) {
	const amount = h("input", { name: "amount", type: "number", required: true, min: "0.01", max: "9999999999.99", step: "0.01", inputMode: "decimal", oninput: update });
	const payer = h("select", { name: "payer" }, members.map((member) => h("option", { value: member.id, selected: isMe(member) }, nameOf(member))));
	const type = h("select", { name: "splitType", onchange: update },
		h("option", { value: "EQUAL" }, "Equally"),
		h("option", { value: "EXACT" }, "By exact amounts"),
		h("option", { value: "PERCENTAGE" }, "By percentage"));
	const people = members.map((member) => ({
		member,
		included: h("input", { type: "checkbox", checked: true, onchange: update }),
		value: h("input", { type: "number", min: "0.01", step: "0.01", inputMode: "decimal", oninput: update }),
	}));
	const status = h("p", { className: "hint", role: "status" });

	function update() {
		const equal = type.value === "EQUAL";
		const chosen = people.filter((person) => person.included.checked);
		for (const { member, included, value } of people) {
			value.hidden = equal || !included.checked;
			value.disabled = value.hidden;
			value.required = !value.hidden;
			value.setAttribute("aria-label", `${type.value === "EXACT" ? "Amount" : "Percent"} for ${member.name}`);
			value.placeholder = type.value === "EXACT" ? "₹" : "%";
		}
		if (chosen.length === 0) {
			status.textContent = "Choose at least one person.";
		} else if (equal) {
			const each = Number(amount.value) / chosen.length;
			status.textContent = each > 0 ? `About ${money(each)} each` : "";
		} else {
			const target = type.value === "EXACT" ? toPaise(amount.value) : 100_00;
			const left = target - chosen.reduce((sum, person) => sum + toPaise(person.value.value), 0);
			const show = (value) => (type.value === "EXACT" ? money(value / 100) : `${value / 100}%`);
			status.textContent = left === 0 ? "Adds up" : left > 0 ? `${show(left)} left to assign` : `${show(-left)} too much`;
		}
	}
	update();

	openDialog("Add an expense", [
		field("What was it for?", { name: "description", required: true, maxLength: 255, autocomplete: "off" }),
		h("div", { className: "pair" }, h("label", {}, "Amount (₹)", amount), h("label", {}, "Paid by", payer)),
		h("label", {}, "Split", type),
		h("fieldset", {}, h("legend", {}, "Between"), people.map(({ member, included, value }) =>
			h("div", { className: "person" }, h("label", {}, included, nameOf(member)), value))),
		status,
	], "Add expense", async (elements) => {
		const participants = people.filter((person) => person.included.checked).map(({ member, value }) =>
			type.value === "EQUAL" ? { userId: member.id } : { userId: member.id, value: Number(value.value) });
		if (participants.length === 0) throw new Error("Choose at least one person to split with.");
		await api("POST", `${base}/expenses`, {
			description: elements.description.value,
			amount: Number(amount.value),
			paidByUserId: Number(payer.value),
			splitType: type.value,
			participants,
		});
		toast("Expense added");
		render();
	});
}

// --- Routing ---

let renderId = 0;

async function render() {
	const id = ++renderId;
	const current = session.get();
	document.getElementById("account").replaceChildren(...(current
		? [h("span", {}, current.user.name), h("button", { onclick: () => { session.clear(); location.hash = "#/"; render(); } }, "Log out")]
		: []));

	let page;
	try {
		const group = location.hash.match(/^#\/groups\/(\d+)$/);
		page = !current ? welcomePage() : group ? await groupPage(group[1]) : await groupsPage();
	} catch (error) {
		if (!session.get()) return toast(error.message);
		page = h("div", { className: "panel" }, empty("This page could not be loaded", error.message, h("a", { href: "#/" }, "Go to your groups")));
	}
	// A slower, older request must not replace a newer page.
	if (id === renderId) main.replaceChildren(...[page].flat().filter(Boolean));
}

window.addEventListener("hashchange", () => {
	document.querySelectorAll("dialog").forEach((dialog) => dialog.close());
	render();
	main.focus();
	scrollTo(0, 0);
});
render();

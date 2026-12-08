-- Synthetic demo data only. Safe to run repeatedly; does not contain personal bank data.
INSERT INTO categories(name,kind) VALUES
('Salary','INCOME'),('Freelance','INCOME'),('Food','EXPENSE'),
('Transport','EXPENSE'),('Shopping','EXPENSE'),('Bills','EXPENSE'),
('Health','EXPENSE'),('Education','EXPENSE'),('Entertainment','EXPENSE'),('Other','EXPENSE')
ON CONFLICT(name) DO NOTHING;

INSERT INTO transactions(title,amount,type,category_id,transaction_date,notes)
SELECT v.title,v.amount,v.kind,c.id,CURRENT_DATE + v.day_offset,'Synthetic demo data'
FROM (VALUES
 ('Monthly salary',65000.00,'INCOME','Salary',-18),
 ('Freelance website work',8500.00,'INCOME','Freelance',-12),
 ('Groceries',2450.00,'EXPENSE','Food',-16),
 ('Cafe and lunch',780.00,'EXPENSE','Food',-9),
 ('Metro and cab',620.00,'EXPENSE','Transport',-14),
 ('Fuel',1500.00,'EXPENSE','Transport',-6),
 ('Online shopping',2199.00,'EXPENSE','Shopping',-11),
 ('Electricity bill',1850.00,'EXPENSE','Bills',-8),
 ('Internet bill',799.00,'EXPENSE','Bills',-5),
 ('Pharmacy',460.00,'EXPENSE','Health',-4),
 ('Online course',1299.00,'EXPENSE','Education',-3),
 ('Movie tickets',650.00,'EXPENSE','Entertainment',-2),
 ('Household supplies',540.00,'EXPENSE','Other',-1)
) AS v(title,amount,kind,category_name,day_offset)
JOIN categories c ON c.name=v.category_name
WHERE NOT EXISTS (SELECT 1 FROM transactions t WHERE t.title=v.title AND t.notes='Synthetic demo data');

INSERT INTO budgets(category_id,month,limit_amount)
SELECT c.id,date_trunc('month',CURRENT_DATE)::date,v.amount
FROM (VALUES ('Food',9000.00),('Transport',4500.00),('Shopping',5000.00),('Bills',4000.00),('Entertainment',2500.00)) v(category_name,amount)
JOIN categories c ON c.name=v.category_name
ON CONFLICT(category_id,month) DO NOTHING;

INSERT INTO investments(name,investment_type,invested_amount,current_value)
SELECT 'Index fund (sample)','MUTUAL_FUND',10000.00,10850.00
WHERE NOT EXISTS (SELECT 1 FROM investments WHERE name='Index fund (sample)');

INSERT INTO recurring_payments(name,payment_type,amount,due_date,frequency,active)
SELECT 'Streaming subscription (sample)','SUBSCRIPTION',299.00,CURRENT_DATE + 5,'MONTHLY',TRUE
WHERE NOT EXISTS (SELECT 1 FROM recurring_payments WHERE name='Streaming subscription (sample)');

-- Repeatable migration: reference data for branches and the skills dictionary.
-- Flyway re-runs this file whenever its content changes, so every statement is idempotent
-- (upsert / insert-ignore). Rows are never deleted here: profiles may reference them.

-- ---------------------------------------------------------------- branches
INSERT INTO branches (code, name, sort_order) VALUES
    ('CSE',   'Computer Science and Engineering', 10),
    ('IT',    'Information Technology', 20),
    ('AIML',  'Artificial Intelligence and Machine Learning', 30),
    ('AIDS',  'Artificial Intelligence and Data Science', 40),
    ('DS',    'Data Science', 50),
    ('CSBS',  'Computer Science and Business Systems', 60),
    ('CYS',   'Cyber Security', 70),
    ('IOT',   'Internet of Things', 80),
    ('ECE',   'Electronics and Communication Engineering', 90),
    ('EEE',   'Electrical and Electronics Engineering', 100),
    ('EE',    'Electrical Engineering', 110),
    ('EIE',   'Electronics and Instrumentation Engineering', 120),
    ('ME',    'Mechanical Engineering', 130),
    ('MCT',   'Mechatronics Engineering', 140),
    ('AUTO',  'Automobile Engineering', 150),
    ('AERO',  'Aerospace Engineering', 160),
    ('CE',    'Civil Engineering', 170),
    ('CHE',   'Chemical Engineering', 180),
    ('BT',    'Biotechnology', 190),
    ('MCA',   'Master of Computer Applications', 200),
    ('BCA',   'Bachelor of Computer Applications', 210),
    ('OTHER', 'Other', 999)
AS new ON DUPLICATE KEY UPDATE name = new.name, sort_order = new.sort_order;

-- ------------------------------------------------------------------ skills
INSERT INTO skills (canonical_name, normalized_name, category) VALUES
    ('Java', 'java', 'LANGUAGE'),
    ('Python', 'python', 'LANGUAGE'),
    ('C', 'c', 'LANGUAGE'),
    ('C++', 'c++', 'LANGUAGE'),
    ('C#', 'c#', 'LANGUAGE'),
    ('JavaScript', 'javascript', 'LANGUAGE'),
    ('TypeScript', 'typescript', 'LANGUAGE'),
    ('Go', 'go', 'LANGUAGE'),
    ('Kotlin', 'kotlin', 'LANGUAGE'),
    ('Swift', 'swift', 'LANGUAGE'),
    ('Rust', 'rust', 'LANGUAGE'),
    ('R', 'r', 'LANGUAGE'),
    ('SQL', 'sql', 'LANGUAGE'),
    ('PHP', 'php', 'LANGUAGE'),
    ('Ruby', 'ruby', 'LANGUAGE'),
    ('Scala', 'scala', 'LANGUAGE'),
    ('Dart', 'dart', 'LANGUAGE'),
    ('Shell Scripting', 'shell scripting', 'LANGUAGE'),
    ('HTML', 'html', 'LANGUAGE'),
    ('CSS', 'css', 'LANGUAGE'),
    ('Spring Boot', 'spring boot', 'FRAMEWORK'),
    ('Spring Framework', 'spring framework', 'FRAMEWORK'),
    ('Hibernate', 'hibernate', 'FRAMEWORK'),
    ('React', 'react', 'FRAMEWORK'),
    ('Angular', 'angular', 'FRAMEWORK'),
    ('Vue.js', 'vue.js', 'FRAMEWORK'),
    ('Node.js', 'node.js', 'FRAMEWORK'),
    ('Express.js', 'express.js', 'FRAMEWORK'),
    ('Next.js', 'next.js', 'FRAMEWORK'),
    ('Django', 'django', 'FRAMEWORK'),
    ('Flask', 'flask', 'FRAMEWORK'),
    ('FastAPI', 'fastapi', 'FRAMEWORK'),
    ('.NET', '.net', 'FRAMEWORK'),
    ('Flutter', 'flutter', 'FRAMEWORK'),
    ('React Native', 'react native', 'FRAMEWORK'),
    ('TensorFlow', 'tensorflow', 'FRAMEWORK'),
    ('PyTorch', 'pytorch', 'FRAMEWORK'),
    ('scikit-learn', 'scikit-learn', 'FRAMEWORK'),
    ('Pandas', 'pandas', 'FRAMEWORK'),
    ('NumPy', 'numpy', 'FRAMEWORK'),
    ('Tailwind CSS', 'tailwind css', 'FRAMEWORK'),
    ('JUnit', 'junit', 'FRAMEWORK'),
    ('Selenium', 'selenium', 'FRAMEWORK'),
    ('Git', 'git', 'TOOL'),
    ('GitHub', 'github', 'TOOL'),
    ('Docker', 'docker', 'TOOL'),
    ('Kubernetes', 'kubernetes', 'TOOL'),
    ('Jenkins', 'jenkins', 'TOOL'),
    ('Linux', 'linux', 'TOOL'),
    ('AWS', 'aws', 'TOOL'),
    ('Microsoft Azure', 'microsoft azure', 'TOOL'),
    ('Google Cloud Platform', 'google cloud platform', 'TOOL'),
    ('MySQL', 'mysql', 'TOOL'),
    ('PostgreSQL', 'postgresql', 'TOOL'),
    ('MongoDB', 'mongodb', 'TOOL'),
    ('Redis', 'redis', 'TOOL'),
    ('Apache Kafka', 'apache kafka', 'TOOL'),
    ('Maven', 'maven', 'TOOL'),
    ('Postman', 'postman', 'TOOL'),
    ('Jira', 'jira', 'TOOL'),
    ('Figma', 'figma', 'TOOL'),
    ('Microsoft Excel', 'microsoft excel', 'TOOL'),
    ('Power BI', 'power bi', 'TOOL'),
    ('Tableau', 'tableau', 'TOOL'),
    ('Data Structures and Algorithms', 'data structures and algorithms', 'CONCEPT'),
    ('Object-Oriented Programming', 'object-oriented programming', 'CONCEPT'),
    ('DBMS', 'dbms', 'CONCEPT'),
    ('Operating Systems', 'operating systems', 'CONCEPT'),
    ('Computer Networks', 'computer networks', 'CONCEPT'),
    ('System Design', 'system design', 'CONCEPT'),
    ('Machine Learning', 'machine learning', 'CONCEPT'),
    ('Deep Learning', 'deep learning', 'CONCEPT'),
    ('Natural Language Processing', 'natural language processing', 'CONCEPT'),
    ('Computer Vision', 'computer vision', 'CONCEPT'),
    ('Generative AI', 'generative ai', 'CONCEPT'),
    ('REST APIs', 'rest apis', 'CONCEPT'),
    ('Microservices', 'microservices', 'CONCEPT'),
    ('Data Analysis', 'data analysis', 'CONCEPT'),
    ('Cloud Computing', 'cloud computing', 'CONCEPT'),
    ('DevOps', 'devops', 'CONCEPT'),
    ('CI/CD', 'ci/cd', 'CONCEPT'),
    ('Agile', 'agile', 'CONCEPT'),
    ('Cyber Security', 'cyber security', 'CONCEPT'),
    ('Software Testing', 'software testing', 'CONCEPT'),
    ('Communication', 'communication', 'SOFT'),
    ('Problem Solving', 'problem solving', 'SOFT'),
    ('Teamwork', 'teamwork', 'SOFT'),
    ('Leadership', 'leadership', 'SOFT')
AS new ON DUPLICATE KEY UPDATE canonical_name = new.canonical_name, category = new.category;

-- ----------------------------------------------------------------- aliases
INSERT IGNORE INTO skill_aliases (alias_normalized, skill_id)
SELECT a.alias, s.id
FROM (
    SELECT 'core java' AS alias, 'java' AS target UNION ALL
    SELECT 'py', 'python' UNION ALL
    SELECT 'python3', 'python' UNION ALL
    SELECT 'cpp', 'c++' UNION ALL
    SELECT 'c plus plus', 'c++' UNION ALL
    SELECT 'csharp', 'c#' UNION ALL
    SELECT 'c sharp', 'c#' UNION ALL
    SELECT 'js', 'javascript' UNION ALL
    SELECT 'es6', 'javascript' UNION ALL
    SELECT 'ts', 'typescript' UNION ALL
    SELECT 'golang', 'go' UNION ALL
    SELECT 'bash', 'shell scripting' UNION ALL
    SELECT 'shell', 'shell scripting' UNION ALL
    SELECT 'html5', 'html' UNION ALL
    SELECT 'css3', 'css' UNION ALL
    SELECT 'springboot', 'spring boot' UNION ALL
    SELECT 'spring-boot', 'spring boot' UNION ALL
    SELECT 'spring', 'spring framework' UNION ALL
    SELECT 'spring mvc', 'spring framework' UNION ALL
    SELECT 'jpa', 'hibernate' UNION ALL
    SELECT 'react.js', 'react' UNION ALL
    SELECT 'reactjs', 'react' UNION ALL
    SELECT 'angularjs', 'angular' UNION ALL
    SELECT 'vue', 'vue.js' UNION ALL
    SELECT 'vuejs', 'vue.js' UNION ALL
    SELECT 'node', 'node.js' UNION ALL
    SELECT 'nodejs', 'node.js' UNION ALL
    SELECT 'express', 'express.js' UNION ALL
    SELECT 'expressjs', 'express.js' UNION ALL
    SELECT 'nextjs', 'next.js' UNION ALL
    SELECT 'dotnet', '.net' UNION ALL
    SELECT 'asp.net', '.net' UNION ALL
    SELECT 'sklearn', 'scikit-learn' UNION ALL
    SELECT 'tailwind', 'tailwind css' UNION ALL
    SELECT 'k8s', 'kubernetes' UNION ALL
    SELECT 'amazon web services', 'aws' UNION ALL
    SELECT 'azure', 'microsoft azure' UNION ALL
    SELECT 'gcp', 'google cloud platform' UNION ALL
    SELECT 'google cloud', 'google cloud platform' UNION ALL
    SELECT 'postgres', 'postgresql' UNION ALL
    SELECT 'mongo', 'mongodb' UNION ALL
    SELECT 'kafka', 'apache kafka' UNION ALL
    SELECT 'excel', 'microsoft excel' UNION ALL
    SELECT 'ms excel', 'microsoft excel' UNION ALL
    SELECT 'powerbi', 'power bi' UNION ALL
    SELECT 'dsa', 'data structures and algorithms' UNION ALL
    SELECT 'data structures', 'data structures and algorithms' UNION ALL
    SELECT 'algorithms', 'data structures and algorithms' UNION ALL
    SELECT 'oop', 'object-oriented programming' UNION ALL
    SELECT 'oops', 'object-oriented programming' UNION ALL
    SELECT 'object oriented programming', 'object-oriented programming' UNION ALL
    SELECT 'database management systems', 'dbms' UNION ALL
    SELECT 'os', 'operating systems' UNION ALL
    SELECT 'cn', 'computer networks' UNION ALL
    SELECT 'networking', 'computer networks' UNION ALL
    SELECT 'ml', 'machine learning' UNION ALL
    SELECT 'dl', 'deep learning' UNION ALL
    SELECT 'nlp', 'natural language processing' UNION ALL
    SELECT 'cv', 'computer vision' UNION ALL
    SELECT 'genai', 'generative ai' UNION ALL
    SELECT 'rest', 'rest apis' UNION ALL
    SELECT 'rest api', 'rest apis' UNION ALL
    SELECT 'restful apis', 'rest apis' UNION ALL
    SELECT 'ci cd', 'ci/cd' UNION ALL
    SELECT 'cicd', 'ci/cd' UNION ALL
    SELECT 'cybersecurity', 'cyber security' UNION ALL
    SELECT 'testing', 'software testing'
) AS a
JOIN skills s ON s.normalized_name = a.target;

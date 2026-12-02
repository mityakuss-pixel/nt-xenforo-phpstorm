package nt.xenforo

class XfEntityValuesTest : XfTestCase() {
    override fun setUp() {
        super.setUp()
        myFixture.addFileToProject("src/addons/Demo/Test/addon.json", "{\"title\": \"Demo\"}")
        addPhp(
            "src/XF/Mvc/Entity/Entity.php",
            "namespace XF\\Mvc\\Entity;\nabstract class Entity\n{\n\tconst UINT = 1;\n\tconst STR = 2;\n\tpublic function get(\$key) {}\n\tpublic function getExistingValue(\$key) {}\n" +
                "\tpublic function set(\$key, \$value, array \$options = []) {}\n\tpublic function bulkSet(array \$values) {}\n\tpublic function isStateChanged(\$key, \$state) {}\n}",
        )
        addPhp(
            "src/XF/Mvc/Entity/Finder.php",
            "namespace XF\\Mvc\\Entity;\nclass Finder\n{\n\t/** @return static */\n\tpublic function where(\$condition, \$operator = null, \$value = null) { return \$this; }\n" +
                "\t/** @return static */\n\tpublic function whereOr(array \$a, ?array \$b = null) { return \$this; }\n}",
        )
        addPhp(
            "src/XF/Entity/Forum.php",
            "namespace XF\\Entity;\nuse XF\\Mvc\\Entity\\Entity;\nclass Forum extends Entity\n{\n\tpublic static function getStructure(\$structure)\n\t{\n" +
                "\t\t\$orders = ['asc', 'desc'];\n\t\t\$structure->columns = ['default_sort_direction' => ['type' => self::STR, 'allowedValues' => \$orders]];\n\t\treturn \$structure;\n\t}\n}",
        )
        addPhp(
            "src/XF/Entity/Thread.php",
            "namespace XF\\Entity;\nuse XF\\Mvc\\Entity\\Entity;\n\n/**\n * @property string \$title\n * @property string \$discussion_state\n */\nclass Thread extends Entity\n{\n" +
                "\tconst STATE_DELETED = 'deleted';\n\n\tpublic static function getStructure(\$structure)\n\t{\n\t\t\$structure->columns = [\n" +
                "\t\t\t'title' => ['type' => self::STR],\n" +
                "\t\t\t'discussion_state' => ['type' => self::STR, 'default' => 'visible',\n\t\t\t\t'allowedValues' => ['visible', 'moderated', self::STATE_DELETED],\n\t\t\t],\n\t\t];\n" +
                "\t\t\$structure->relations = ['Forum' => ['entity' => 'XF:Forum']];\n\t\treturn \$structure;\n\t}\n}",
        )
        addPhp(
            "src/addons/Demo/Test/XF/Entity/Thread.php",
            "namespace Demo\\Test\\XF\\Entity;\nclass Thread extends XFCP_Thread\n{\n\tpublic static function getStructure(\$structure)\n\t{\n" +
                "\t\t\$structure = parent::getStructure(\$structure);\n\t\t\$structure->columns['discussion_state']['allowedValues'][] = 'demo_archived';\n\t\treturn \$structure;\n\t}\n}",
        )
        addPhp(
            "src/addons/Demo/Test/Pub/Controller/View.php",
            "namespace Demo\\Test\\Pub\\Controller;\nclass View\n{\n\tpublic function actionIndex()\n\t{\n\t\t\$thread = new \\XF\\Entity\\Thread();\n" +
                "\t\treturn \$this->view('Demo:View', 'demo_view', ['thread' => \$thread]);\n\t}\n}",
        )
    }

    fun testComparisonsAndAssignments() {
        for (statement in listOf(
            "if (\$thread->discussion_state == '<caret>') {}",
            "if (\$thread->discussion_state !== '<caret>') {}",
            "if ('<caret>' === \$thread->discussion_state) {}",
            "if (\$thread->get('discussion_state') == '<caret>') {}",
            "\$thread->discussion_state = '<caret>';",
            "\$thread->discussion_state = \$flag ? '<caret>' : 'deleted';",
            "\$thread->discussion_state = \$state ?? '<caret>';",
            "if (in_array(\$thread->discussion_state, ['visible', '<caret>'])) {}",
            "switch (\$thread->discussion_state) { case '<caret>': break; }",
            "\$x = match (\$thread->discussion_state) { '<caret>' => 1, default => 2 };",
        )) assertStates(statement, complete(statement))
    }

    fun testEntityMethods() {
        for (statement in listOf(
            "\$thread->set('discussion_state', '<caret>');",
            "\$thread->isStateChanged('discussion_state', '<caret>');",
            "\$thread->bulkSet(['title' => 'x', 'discussion_state' => '<caret>']);",
            "\$this->em()->findOne('XF:Thread', ['discussion_state' => '<caret>']);",
        )) assertStates(statement, complete(statement))
    }

    fun testFinderConditions() {
        for (arguments in listOf(
            "where('discussion_state', '<caret>')",
            "where('discussion_state', '=', '<caret>')",
            "where('discussion_state', ['visible', '<caret>'])",
            "where(['discussion_state' => '<caret>'])",
            "where(['discussion_state' => ['visible', '<caret>']])",
            "where([['discussion_state', '<>', '<caret>']])",
            "whereOr(['discussion_state', '<caret>'], ['title', 'x'])",
            "whereOr([['discussion_state', '<caret>'], ['title', 'x']])",
        )) assertStates(arguments, complete("\\XF::finder('XF:Thread')->$arguments;"))
    }

    fun testOtherStringsStayUntouched() {
        for (statement in listOf(
            "if (\$thread->title == '<caret>') {}",
            "\$thread->set('title', '<caret>');",
            "\\XF::finder('XF:Thread')->where('discussion_state', '<caret>', 'visible');",
            "\\XF::finder('XF:Thread')->where(['title' => '<caret>', 'discussion_state' => 'visible']);",
            "\$x = \$thread->discussion_state . '<caret>';",
        )) assertDoesntContain(complete(statement), "moderated", "demo_archived")
    }

    fun testRelationsAndVariableValues() {
        assertContainsElements(complete("if (\$thread->Forum->default_sort_direction == '<caret>') {}"), "asc", "desc")
        assertContainsElements(complete("\\XF::finder('XF:Thread')->where('Forum.default_sort_direction', '<caret>');"), "asc", "desc")
    }

    fun testInsideExtensionClass() {
        val text = "<?php\nnamespace Demo\\Test\\XF\\Entity;\nclass Thread extends XFCP_Thread\n{\n\tpublic function demo(Thread \$thread)\n\t{\n\t\treturn \$thread->discussion_state == '<caret>';\n\t}\n}\n"
        addPhp("src/addons/Demo/Test/XF/Entity/XFCP_Thread.php", "namespace Demo\\Test\\XF\\Entity;\nclass XFCP_Thread extends \\XF\\Entity\\Thread {}")
        val file = myFixture.findFileInTempDir("src/addons/Demo/Test/XF/Entity/Thread.php")
        myFixture.saveText(file, text.replace("<caret>", ""))
        myFixture.configureFromExistingVirtualFile(file)
        myFixture.editor.caretModel.moveToOffset(text.indexOf("<caret>"))
        assertContainsElements(variants(), "visible", "moderated", "deleted")
    }

    fun testDefaultInStructure() {
        val variants = complete("\$structure->columns = ['demo_mode' => ['type' => 2, 'default' => '<caret>', 'allowedValues' => ['demo_one', 'demo_two']]];")
        assertContainsElements(variants, "demo_one", "demo_two")
    }

    fun testTemplates() {
        for (text in listOf(
            "<xf:if is=\"\$thread.discussion_state == '<caret>'\"></xf:if>",
            "<xf:if is=\"{\$thread.discussion_state} != '<caret>'\"></xf:if>",
            "{{ \$thread.discussion_state == '<caret>' ? 1 : 2 }}",
            "<xf:if is=\"in_array(\$thread.discussion_state, ['visible', '<caret>'])\"></xf:if>",
        )) {
            configure(text)
            assertStates(text, variants())
        }
        configure("<xf:if is=\"\$thread.title == '<caret>'\"></xf:if>")
        assertDoesntContain(variants(), "visible", "moderated")
    }

    private fun assertStates(source: String, variants: List<String>) {
        assertTrue("$source -> $variants", variants.containsAll(listOf("visible", "moderated", "deleted", "demo_archived")))
    }

    private fun complete(statement: String): List<String> {
        files++
        val text = "<?php\n\nnamespace Demo\\Test\\Pub\\Controller;\n\nclass Demo$files\n{\n\tpublic function actionIndex(\\XF\\Entity\\Thread \$thread)\n\t{\n\t\t$statement\n\t}\n}\n"
        val file = myFixture.addFileToProject("src/addons/Demo/Test/Pub/Controller/Demo$files.php", text.replace("<caret>", ""))
        myFixture.configureFromExistingVirtualFile(file.virtualFile)
        myFixture.editor.caretModel.moveToOffset(text.indexOf("<caret>"))
        return variants()
    }

    private fun configure(text: String) {
        val path = "src/addons/Demo/Test/_output/templates/public/demo_view.html"
        val file = myFixture.tempDirFixture.getFile(path) ?: myFixture.addFileToProject(path, "").virtualFile
        myFixture.saveText(file, text.replace("<caret>", ""))
        myFixture.configureFromExistingVirtualFile(file)
        myFixture.editor.caretModel.moveToOffset(text.indexOf("<caret>"))
    }

    private fun variants(): List<String> = myFixture.completeBasic()?.map { it.lookupString }.orEmpty()

    private fun addPhp(path: String, text: String) {
        myFixture.addFileToProject(path, "<?php\n$text\n")
    }

    private var files = 0
}
